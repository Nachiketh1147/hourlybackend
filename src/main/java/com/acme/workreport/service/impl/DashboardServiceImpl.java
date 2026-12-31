package com.acme.workreport.service.impl;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.ReportStatus;
import com.acme.workreport.domain.WhatsAppSubmissionLog;
import com.acme.workreport.dto.*;
import com.acme.workreport.mapper.ReportMapper;
import com.acme.workreport.repository.EmployeeReportRepository;
import com.acme.workreport.repository.EmployeeRepository;
import com.acme.workreport.repository.WhatsAppSubmissionLogRepository;
import com.acme.workreport.service.DashboardService;
import com.acme.workreport.service.ScheduleService;
import com.acme.workreport.service.ScheduleService.PeriodWindow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final EmployeeRepository employees;
    private final EmployeeReportRepository reports;
    private final WhatsAppSubmissionLogRepository logs;
    private final ScheduleService schedule;
    private final ReportMapper mapper;
    private final AppProperties props;
    private final com.acme.workreport.service.WhatsAppSettingsService settings;

    @Override
    @Transactional(readOnly = true)
    public DashboardResponse dashboard() {
        Instant now = schedule.now();
        LocalDate today = LocalDate.ofInstant(now, schedule.zone());
        boolean workingDay = schedule.isWorkingDay(today);

        long submitted = reports.countByReportDateAndStatus(today, ReportStatus.SUBMITTED);
        long missed = reports.countByReportDateAndStatus(today, ReportStatus.MISSED);

        long pending = 0;
        List<TimelineEntry> current = new java.util.ArrayList<>();
        for (PeriodWindow w : schedule.windowsFor(today)) {
            if (w.isClosed(now)) {
                continue;
            }
            long expected = employees.countByActiveTrueAndDeletedFalseAndCreatedAtBefore(w.closesAt().toInstant());
            long done = reports.countByReportDateAndPeriodIdAndStatus(today, w.period().getId(), ReportStatus.SUBMITTED);
            pending += Math.max(0, expected - done);
            if (w.isOpen(now)) {
                current.add(new TimelineEntry(w.period().getId(), w.period().getCode(), w.period().getName(),
                        w.opensAt().toInstant(), w.closesAt().toInstant(), TimelineEntry.OPEN, null, null));
            }
        }

        NextPeriod next = schedule.nextSubmission(now).map(w -> new NextPeriod(w.period().getId(), w.period().getCode(),
                w.period().getName(), w.date(), w.opensAt().toInstant(), w.closesAt().toInstant())).orElse(null);

        List<SubmissionLogResponse> todayLogs = logs.findByReportDate(today).stream()
                .sorted(Comparator.comparingInt((WhatsAppSubmissionLog l) -> l.getPeriod().getSortOrder()))
                .map(mapper::toResponse).toList();

        AppProperties.Whatsapp wa = props.getWhatsapp();
        boolean configured = "CLOUD_API".equals(wa.getProvider())
                && !wa.getPhoneNumberId().isBlank() && !wa.getAccessToken().isBlank();
        com.acme.workreport.domain.WhatsAppSettings dest = settings.current();

        return new DashboardResponse(now, schedule.zone().getId(), workingDay,
                employees.countByActiveTrueAndDeletedFalse(), submitted, missed, pending,
                current, next, todayLogs,
                new DashboardResponse.WhatsAppConfigStatus(wa.getProvider(), configured, dest.getRecipientType().name(),
                        mask(dest.getRecipientType(), dest.getRecipient())));
    }

    private static String mask(com.acme.workreport.domain.RecipientType type, String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        if (type == com.acme.workreport.domain.RecipientType.PHONE && value.length() > 6) {
            return "+" + value.substring(0, 2) + " ••••••" + value.substring(value.length() - 4);
        }
        return value.length() <= 6 ? "••••" : "••••" + value.substring(value.length() - 6);
    }
}
