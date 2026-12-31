package com.acme.workreport.service.impl;

import com.acme.workreport.domain.SubmissionStatus;
import com.acme.workreport.domain.WhatsAppSubmissionLog;
import com.acme.workreport.dto.DeliveryAttemptResponse;
import com.acme.workreport.dto.SubmissionLogResponse;
import com.acme.workreport.exception.ApiException;
import com.acme.workreport.mapper.ReportMapper;
import com.acme.workreport.repository.WhatsAppDeliveryAttemptRepository;
import com.acme.workreport.repository.WhatsAppSubmissionLogRepository;
import com.acme.workreport.service.ScheduleService;
import com.acme.workreport.service.WhatsAppLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WhatsAppLogServiceImpl implements WhatsAppLogService {

    private final WhatsAppSubmissionLogRepository logs;
    private final WhatsAppDeliveryAttemptRepository attempts;
    private final ScheduleService schedule;
    private final ReportMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<SubmissionLogResponse> list(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : schedule.today();
        LocalDate start = schedule.clampToHistory(from);
        return logs.findByReportDateBetweenOrderByReportDateDescPeriodSortOrderDesc(start, end).stream()
                .map(mapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryAttemptResponse> attempts(Long logId) {
        logs.findById(logId).orElseThrow(() -> ApiException.notFound("Submission not found."));
        return attempts.findBySubmissionLogIdOrderByIdAsc(logId).stream()
                .map(a -> new DeliveryAttemptResponse(a.getAttemptNo(), a.getChunkIndex(), a.isSuccess(), a.getHttpStatus(),
                        a.getWhatsappMessageId(), a.getErrorMessage(), a.getCreatedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public String message(Long logId) {
        return logs.findById(logId).orElseThrow(() -> ApiException.notFound("Submission not found.")).getMessageBody();
    }

    @Override
    @Transactional
    public SubmissionLogResponse retry(Long logId) {
        WhatsAppSubmissionLog entry = logs.findWithPeriodById(logId)
                .orElseThrow(() -> ApiException.notFound("Submission not found."));
        if (entry.getStatus() != SubmissionStatus.FAILED && entry.getStatus() != SubmissionStatus.EXHAUSTED) {
            throw ApiException.conflict("NOT_RETRYABLE",
                    "Only failed submissions can be retried. This one is " + entry.getStatus() + ".");
        }
        // Re-queue; the scheduler delivers it on its next tick. Already-confirmed message parts are never re-sent.
        entry.setStatus(SubmissionStatus.FAILED);
        entry.setAttempts(0);
        entry.setNextAttemptAt(schedule.now());
        entry.setLockedUntil(null);
        return mapper.toResponse(logs.save(entry));
    }
}
