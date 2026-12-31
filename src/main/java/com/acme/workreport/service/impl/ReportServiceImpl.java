package com.acme.workreport.service.impl;

import com.acme.workreport.domain.*;
import com.acme.workreport.dto.*;
import com.acme.workreport.exception.ApiException;
import com.acme.workreport.mapper.ReportMapper;
import com.acme.workreport.repository.EmployeeReportRepository;
import com.acme.workreport.repository.ReportingPeriodRepository;
import com.acme.workreport.repository.WhatsAppSubmissionLogRepository;
import com.acme.workreport.service.ReportService;
import com.acme.workreport.service.ScheduleService;
import com.acme.workreport.service.ScheduleService.PeriodWindow;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);

    private final ReportingPeriodRepository periods;
    private final EmployeeReportRepository reports;
    private final WhatsAppSubmissionLogRepository logs;
    private final ScheduleService schedule;
    private final ReportMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<PeriodResponse> periods() {
        return periods.findAllByOrderBySortOrderAsc().stream().map(mapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public WorkspaceResponse workspace(Employee employee) {
        Instant now = schedule.now();
        LocalDate today = LocalDate.ofInstant(now, schedule.zone());
        boolean workingDay = schedule.isWorkingDay(today);

        Map<Long, EmployeeReport> mine = reports.findForEmployeeOnDate(employee.getId(), today).stream()
                .collect(Collectors.toMap(r -> r.getPeriod().getId(), Function.identity()));

        List<TimelineEntry> timeline = new ArrayList<>();
        for (PeriodWindow w : schedule.windowsFor(today)) {
            EmployeeReport r = mine.get(w.period().getId());
            boolean open = w.isOpen(now);
            boolean closed = w.isClosed(now);
            String state = open ? TimelineEntry.OPEN : closed ? TimelineEntry.CLOSED : TimelineEntry.UPCOMING;

            ReportStatus status = r != null ? r.getStatus()
                    : (closed && employee.getCreatedAt().isBefore(w.closesAt().toInstant())) ? ReportStatus.MISSED : null;
            // Only an open period exposes content: the active workspace never shows closed or earlier reports.
            ReportResponse body = (open && r != null) ? mapper.toResponse(r, null) : null;

            timeline.add(new TimelineEntry(w.period().getId(), w.period().getCode(), w.period().getName(),
                    w.opensAt().toInstant(), w.closesAt().toInstant(), state, status, body));
        }
        List<TimelineEntry> open = timeline.stream().filter(t -> TimelineEntry.OPEN.equals(t.state())).toList();
        NextPeriod next = schedule.nextToOpen(now).map(w -> new NextPeriod(w.period().getId(), w.period().getCode(),
                w.period().getName(), w.date(), w.opensAt().toInstant(), w.closesAt().toInstant())).orElse(null);

        return new WorkspaceResponse(now, schedule.zone().getId(), workingDay, timeline, open, next);
    }

    @Override
    @Transactional
    public ReportResponse submit(Employee employee, SubmitReportRequest request) {
        Instant now = schedule.now();
        LocalDate today = LocalDate.ofInstant(now, schedule.zone());

        if (!schedule.isWorkingDay(today)) {
            throw ApiException.conflict("NOT_WORKING_DAY", "Reports are not collected today.");
        }
        ReportingPeriod period = periods.findById(request.periodId())
                .orElseThrow(() -> ApiException.notFound("Reporting period not found."));
        PeriodWindow window = schedule.windowFor(today, period.getId()).orElseThrow(
                () -> ApiException.conflict("NOT_WORKING_DAY", "Reports are not collected today."));

        if (now.isBefore(window.opensAt().toInstant())) {
            throw ApiException.conflict("PERIOD_NOT_OPEN",
                    period.getName() + " opens at " + window.opensAt().format(TIME) + ".");
        }
        if (window.isClosed(now)) {
            throw ApiException.conflict("PERIOD_CLOSED",
                    period.getName() + " closed at " + window.closesAt().format(TIME)
                            + ". It can no longer be submitted or edited.");
        }

        String text = request.workDescription().trim();
        if (text.isEmpty()) {
            throw ApiException.badRequest("VALIDATION_FAILED", "Describe your work before submitting.");
        }

        EmployeeReport report = reports.findByEmployeeIdAndPeriodIdAndReportDate(employee.getId(), period.getId(), today)
                .orElse(null);
        if (report != null && report.getStatus() == ReportStatus.MISSED) {
            throw ApiException.conflict("REPORT_LOCKED", period.getName() + " was marked as missed and is locked.");
        }
        if (report == null) {
            report = new EmployeeReport();
            report.setEmployee(employee);
            report.setPeriod(period);
            report.setReportDate(today);
        }
        report.setStatus(ReportStatus.SUBMITTED);
        report.setWorkDescription(text);
        report.setSubmittedAt(now);
        return mapper.toResponse(reports.saveAndFlush(report), null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> history(Employee employee, LocalDate from, LocalDate to, Long periodId,
                                                ReportStatus status, int page, int size) {
        // The employee id comes from the authenticated principal, never from the request: no cross-employee access.
        Page<EmployeeReport> result = reports.findAll(
                ReportSpecifications.search(employee.getId(), schedule.clampToHistory(from), to, periodId, status), pageable(page, size, false));
        return PageResponse.of(result, r -> mapper.toResponse(r, null));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> search(Long employeeId, LocalDate from, LocalDate to, Long periodId,
                                               ReportStatus status, int page, int size) {
        Page<EmployeeReport> result = reports.findAll(
                ReportSpecifications.search(employeeId, schedule.clampToHistory(from), to, periodId, status), pageable(page, size, true));

        Set<LocalDate> dates = result.getContent().stream().map(EmployeeReport::getReportDate).collect(Collectors.toSet());
        Map<String, SubmissionStatus> delivery = new HashMap<>();
        if (!dates.isEmpty()) {
            for (WhatsAppSubmissionLog l : logs.findByReportDateIn(dates)) {
                delivery.put(l.getPeriod().getId() + "|" + l.getReportDate(), l.getStatus());
            }
        }
        return PageResponse.of(result, r -> mapper.toResponse(r,
                delivery.get(r.getPeriod().getId() + "|" + r.getReportDate())));
    }

    private PageRequest pageable(int page, int size, boolean admin) {
        Sort sort = Sort.by(Sort.Order.desc("reportDate"), Sort.Order.desc("period.sortOrder"));
        if (admin) {
            sort = sort.and(Sort.by(Sort.Order.asc("employee.name")));
        }
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), sort);
    }
}
