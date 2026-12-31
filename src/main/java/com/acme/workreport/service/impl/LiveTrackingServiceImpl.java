package com.acme.workreport.service.impl;

import com.acme.workreport.domain.Employee;
import com.acme.workreport.domain.EmployeeReport;
import com.acme.workreport.domain.ReportStatus;
import com.acme.workreport.dto.LiveResponse;
import com.acme.workreport.dto.LiveResponse.LiveCell;
import com.acme.workreport.dto.LiveResponse.LiveEmployee;
import com.acme.workreport.dto.LiveResponse.LivePeriod;
import com.acme.workreport.dto.TimelineEntry;
import com.acme.workreport.repository.EmployeeReportRepository;
import com.acme.workreport.repository.EmployeeRepository;
import com.acme.workreport.repository.WhatsAppSubmissionLogRepository;
import com.acme.workreport.domain.WhatsAppSubmissionLog;
import com.acme.workreport.service.LiveTrackingService;
import com.acme.workreport.service.ScheduleService;
import com.acme.workreport.service.ScheduleService.PeriodWindow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class LiveTrackingServiceImpl implements LiveTrackingService {

    private final EmployeeRepository employees;
    private final EmployeeReportRepository reports;
    private final WhatsAppSubmissionLogRepository logs;
    private final ScheduleService schedule;

    @Override
    @Transactional(readOnly = true)
    public LiveResponse today() {
        Instant now = schedule.now();
        LocalDate today = LocalDate.ofInstant(now, schedule.zone());
        List<PeriodWindow> windows = schedule.windowsFor(today);
        Map<Long, WhatsAppSubmissionLog> logByPeriod = new HashMap<>();
        logs.findByReportDate(today).forEach(l -> logByPeriod.put(l.getPeriod().getId(), l));

        Map<String, EmployeeReport> byKey = new HashMap<>();
        for (EmployeeReport r : reports.findAllForDate(today)) {
            byKey.put(r.getEmployee().getId() + "|" + r.getPeriod().getId(), r);
        }

        List<Employee> active = employees.findAllByDeletedFalseOrderByNameAsc().stream().filter(Employee::isActive).toList();
        List<LiveEmployee> rows = new ArrayList<>();
        Map<Long, int[]> counts = new HashMap<>(); // periodId -> {submitted, missed, pending, total}
        windows.forEach(w -> counts.put(w.period().getId(), new int[4]));

        for (Employee e : active) {
            List<LiveCell> cells = new ArrayList<>();
            for (PeriodWindow w : windows) {
                EmployeeReport r = byKey.get(e.getId() + "|" + w.period().getId());
                boolean expected = e.getCreatedAt().isBefore(w.closesAt().toInstant());
                int[] c = counts.get(w.period().getId());
                String status;
                if (r != null && r.getStatus() == ReportStatus.SUBMITTED) {
                    status = "SUBMITTED";
                } else if (r != null) {
                    status = "MISSED";
                } else if (w.isClosed(now)) {
                    status = expected ? "MISSED" : "NA"; // the row is materialised a few seconds after the deadline
                } else if (!expected) {
                    status = "NA";
                } else {
                    status = w.isOpen(now) ? "PENDING" : "UPCOMING";
                }
                switch (status) {
                    case "SUBMITTED" -> { c[0]++; c[3]++; }
                    case "MISSED" -> { c[1]++; c[3]++; }
                    case "PENDING", "UPCOMING" -> { c[2]++; c[3]++; }
                    default -> { }
                }
                cells.add(new LiveCell(w.period().getId(), status,
                        r != null ? r.getSubmittedAt() : null, r != null ? r.getWorkDescription() : null));
            }
            rows.add(new LiveEmployee(e.getId(), e.getName(), e.getEmail(), cells));
        }

        List<LivePeriod> periods = windows.stream().map(w -> {
            int[] c = counts.get(w.period().getId());
            String state = w.isOpen(now) ? TimelineEntry.OPEN : w.isClosed(now) ? TimelineEntry.CLOSED : TimelineEntry.UPCOMING;
            WhatsAppSubmissionLog log = logByPeriod.get(w.period().getId());
            return new LivePeriod(w.period().getId(), w.period().getCode(), w.period().getName(),
                    w.opensAt().toInstant(), w.closesAt().toInstant(), w.period().getWorkStart(), w.period().getWorkEnd(),
                    state, c[0], c[1], c[2], c[3],
                    log != null ? log.getStatus() : null, log != null ? log.getSentAt() : null);
        }).toList();

        return new LiveResponse(now, schedule.zone().getId(), schedule.isWorkingDay(today), periods, rows);
    }
}
