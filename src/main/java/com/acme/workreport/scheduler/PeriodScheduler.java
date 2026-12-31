package com.acme.workreport.scheduler;

import com.acme.workreport.service.PeriodProcessingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls the database for closed periods that still need processing. Polling (instead of four fixed cron triggers)
 * means a restart or an outage never loses a submission: on the next tick everything overdue is picked up, exactly once.
 * Submissions occur within one poll interval (default 15s) after 11:45, 1:30, 4:15 and 6:10 IST.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PeriodScheduler {

    private final PeriodProcessingService processing;

    @Scheduled(fixedDelayString = "${app.schedule.poll-interval-ms:15000}",
            initialDelayString = "${app.schedule.initial-delay-ms:5000}")
    public void tick() {
        try {
            processing.processDue();
        } catch (RuntimeException e) {
            log.error("Scheduler tick failed; will retry on the next tick", e);
        }
    }
}
