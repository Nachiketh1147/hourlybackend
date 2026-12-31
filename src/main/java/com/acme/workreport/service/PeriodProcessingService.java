
package com.acme.workreport.service.impl;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.*;
import com.acme.workreport.repository.EmployeeReportRepository;
import com.acme.workreport.repository.ReportingPeriodRepository;
import com.acme.workreport.repository.WhatsAppDeliveryAttemptRepository;
import com.acme.workreport.repository.WhatsAppSubmissionLogRepository;
import com.acme.workreport.service.PeriodProcessingService;
import com.acme.workreport.service.ScheduleService;
import com.acme.workreport.service.WhatsAppSettingsService;
import com.acme.workreport.service.ScheduleService.PeriodWindow;
import com.acme.workreport.whatsapp.ConsolidatedMessageBuilder;
import com.acme.workreport.whatsapp.MessageChunker;
import com.acme.workreport.whatsapp.RetryPolicy;
import com.acme.workreport.whatsapp.SendResult;
import com.acme.workreport.whatsapp.WhatsAppGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

@Slf4j
@Service
public class PeriodProcessingServiceImpl implements PeriodProcessingService {

    private static final EnumSet<SubmissionStatus> DELIVERABLE =
            EnumSet.of(
                    SubmissionStatus.PENDING,
                    SubmissionStatus.FAILED,
                    SubmissionStatus.IN_PROGRESS
            );

    private static final int MAX_ERROR_LENGTH = 1000;

    private final ScheduleService schedule;
    private final AppProperties props;
    private final ReportingPeriodRepository periods;
    private final EmployeeReportRepository reports;
    private final WhatsAppSubmissionLogRepository logs;
    private final WhatsAppDeliveryAttemptRepository attempts;
    private final WhatsAppGateway gateway;
    private final ConsolidatedMessageBuilder messageBuilder;
    private final MessageChunker chunker;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final WhatsAppSettingsService settingsService;

    public PeriodProcessingServiceImpl(
            ScheduleService schedule,
            AppProperties props,
            ReportingPeriodRepository periods,
            EmployeeReportRepository reports,
            WhatsAppSubmissionLogRepository logs,
            WhatsAppDeliveryAttemptRepository attempts,
            WhatsAppGateway gateway,
            ConsolidatedMessageBuilder messageBuilder,
            MessageChunker chunker,
            PlatformTransactionManager txManager,
            Clock clock,
            WhatsAppSettingsService settingsService
    ) {
        this.schedule = schedule;
        this.props = props;
        this.periods = periods;
        this.reports = reports;
        this.logs = logs;
        this.attempts = attempts;
        this.gateway = gateway;
        this.messageBuilder = messageBuilder;
        this.chunker = chunker;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
        this.settingsService = settingsService;
    }

    @Override
    public void processDue() {

        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, schedule.zone());

        int delay = props.getSchedule().getProcessingDelaySeconds();

        for (int back = props.getSchedule().getCatchUpDays(); back >= 0; back--) {

            LocalDate date = today.minusDays(back);

            for (PeriodWindow window : schedule.windowsFor(date)) {

                if (now.isBefore(
                        window.closesAt().toInstant().plusSeconds(delay)
                )) {
                    continue;
                }

                try {
                    ensureSnapshot(window);
                } catch (RuntimeException e) {
                    log.error(
                            "Could not prepare submission for {} on {}",
                            window.period().getCode(),
                            date,
                            e
                    );
                }
            }
        }

        // Deliver / retry every unfinished submission.
        List<WhatsAppSubmissionLog> unfinished =
                new java.util.ArrayList<>(logs.findByStatusIn(DELIVERABLE));

        unfinished.sort(
                java.util.Comparator.comparing(WhatsAppSubmissionLog::getId)
        );

        for (WhatsAppSubmissionLog pending : unfinished) {

            try {
                deliver(pending.getId());
            } catch (RuntimeException e) {
                log.error(
                        "Delivery run failed for submission {}",
                        pending.getId(),
                        e
                );
            }
        }
    }

    /**
     * Creates the message snapshot once per period and date.
     */
    void ensureSnapshot(PeriodWindow window) {

        Long periodId = window.period().getId();
        LocalDate date = window.date();

        if (logs.findByPeriodIdAndReportDate(periodId, date).isPresent()) {
            return;
        }

        try {

            tx.executeWithoutResult(status -> {

                reports.markMissing(
                        periodId,
                        date,
                        window.closesAt().toInstant()
                );

                List<EmployeeReport> submitted =
                        reports.findForPeriod(
                                periodId,
                                date,
                                ReportStatus.SUBMITTED
                        );

                List<EmployeeReport> missed =
                        reports.findForPeriod(
                                periodId,
                                date,
                                ReportStatus.MISSED
                        );

                if (submitted.isEmpty() && missed.isEmpty()) {
                    return;
                }

                String body = messageBuilder.build(
                        window,
                        submitted,
                        missed,
                        settingsService.current()
                );

                WhatsAppSubmissionLog entry =
                        new WhatsAppSubmissionLog();

                entry.setPeriod(periods.getReferenceById(periodId));
                entry.setReportDate(date);
                entry.setStatus(SubmissionStatus.PENDING);
                entry.setMessageBody(body);
                entry.setSubmittedCount(submitted.size());
                entry.setMissedCount(missed.size());

                entry.setTotalChunks(
                        chunker.split(
                                body,
                                props.getWhatsapp().getMaxChunkLength()
                        ).size()
                );

                logs.saveAndFlush(entry);

                log.info(
                        "Prepared WhatsApp submission for {} on {}: {} submitted, {} missed",
                        window.period().getCode(),
                        date,
                        submitted.size(),
                        missed.size()
                );
            });

        } catch (DataIntegrityViolationException e) {

            log.debug(
                    "Submission for {} on {} was created concurrently by another worker",
                    window.period().getCode(),
                    date
            );
        }
    }

    /**
     * Claims and delivers one submission.
     */
    void deliver(Long logId) {

        AppProperties.Whatsapp cfg = props.getWhatsapp();
        Instant now = clock.instant();

        Integer claimed = tx.execute(s ->
                logs.claim(
                        logId,
                        now,
                        now.plusSeconds(cfg.getLockSeconds()),
                        SubmissionStatus.IN_PROGRESS,
                        List.of(
                                SubmissionStatus.PENDING,
                                SubmissionStatus.FAILED
                        )
                )
        );

        if (claimed == null || claimed == 0) {
            return;
        }

        WhatsAppSubmissionLog entry =
                logs.findWithPeriodById(logId).orElseThrow();

        List<String> chunks = chunker.split(
                entry.getMessageBody(),
                cfg.getMaxChunkLength()
        );

        int total = chunks.size();

        boolean anyDryRun = false;

        WhatsAppSettings destination = settingsService.current();

        for (int i = entry.getSentChunks(); i < total; i++) {

            String text = total > 1
                    ? "(" + (i + 1) + "/" + total + ")\n" + chunks.get(i)
                    : chunks.get(i);

            SendResult result;

            try {

                result = gateway.send(
                        destination.getRecipientType(),
                        destination.getRecipient(),
                        text
                );

            } catch (RuntimeException e) {

                result = SendResult.failure(
                        null,
                        e.getClass().getSimpleName() + ": " + e.getMessage()
                );
            }

            recordAttempt(entry, i, result);

            if (!result.success()) {
                markFailed(entry, result.error());
                return;
            }

            // Record whether any chunk was sent in DRY_RUN mode.
            anyDryRun |= result.dryRun();

            entry.setSentChunks(i + 1);

            if (result.messageId() != null) {

                entry.setWhatsappMessageIds(
                        entry.getWhatsappMessageIds() == null
                                ? result.messageId()
                                : entry.getWhatsappMessageIds()
                                + "," + result.messageId()
                );
            }

            saveProgress(entry);
        }

        markDelivered(entry, anyDryRun);
    }

    private void recordAttempt(
            WhatsAppSubmissionLog entry,
            int chunkIndex,
            SendResult result
    ) {

        WhatsAppDeliveryAttempt a = new WhatsAppDeliveryAttempt();

        a.setSubmissionLogId(entry.getId());
        a.setAttemptNo(entry.getAttempts());
        a.setChunkIndex(chunkIndex);
        a.setSuccess(result.success());
        a.setHttpStatus(result.httpStatus());
        a.setWhatsappMessageId(result.messageId());
        a.setErrorMessage(truncate(result.error()));
        a.setCreatedAt(clock.instant());

        tx.executeWithoutResult(s -> attempts.save(a));
    }

    private void saveProgress(WhatsAppSubmissionLog entry) {

        tx.executeWithoutResult(s -> logs.save(entry));
    }

    private void markDelivered(
            WhatsAppSubmissionLog entry,
            boolean dryRun
    ) {

        entry.setStatus(
                dryRun
                        ? SubmissionStatus.DRY_RUN
                        : SubmissionStatus.SENT
        );

        entry.setLastError(null);
        entry.setLockedUntil(null);
        entry.setNextAttemptAt(null);

        entry.setSentAt(
                dryRun
                        ? null
                        : clock.instant()
        );

        // The reporting workspace for this period is closed and cleared.
        entry.setWorkspaceCleared(true);

        tx.executeWithoutResult(s -> logs.save(entry));

        log.info(
                "WhatsApp submission {} finished with status {}",
                entry.getId(),
                entry.getStatus()
        );
    }

    private void markFailed(
            WhatsAppSubmissionLog entry,
            String error
    ) {

        AppProperties.Whatsapp cfg = props.getWhatsapp();

        boolean exhausted =
                entry.getAttempts() >= cfg.getMaxAttempts();

        entry.setLastError(truncate(error));
        entry.setLockedUntil(null);

        if (exhausted) {

            entry.setStatus(SubmissionStatus.EXHAUSTED);
            entry.setNextAttemptAt(null);

            log.error(
                    "WhatsApp submission {} exhausted after {} attempts: {}",
                    entry.getId(),
                    entry.getAttempts(),
                    error
            );

        } else {

            long wait = RetryPolicy.backoffSeconds(
                    entry.getAttempts(),
                    cfg.getInitialBackoffSeconds(),
                    cfg.getMaxBackoffSeconds()
            );

            entry.setStatus(SubmissionStatus.FAILED);
            entry.setNextAttemptAt(
                    clock.instant().plusSeconds(wait)
            );

            log.warn(
                    "WhatsApp submission {} failed (attempt {}), retrying in {}s: {}",
                    entry.getId(),
                    entry.getAttempts(),
                    wait,
                    error
            );
        }

        tx.executeWithoutResult(s -> logs.save(entry));
    }

    private static String truncate(String s) {

        if (s == null) {
            return null;
        }

        return s.length() <= MAX_ERROR_LENGTH
                ? s
                : s.substring(0, MAX_ERROR_LENGTH) + "…";
    }
}
