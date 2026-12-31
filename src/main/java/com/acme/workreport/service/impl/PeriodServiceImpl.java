package com.acme.workreport.service.impl;

import com.acme.workreport.domain.ReportingPeriod;
import com.acme.workreport.dto.PeriodResponse;
import com.acme.workreport.dto.PeriodTimesRequest;
import com.acme.workreport.exception.ApiException;
import com.acme.workreport.mapper.ReportMapper;
import com.acme.workreport.repository.ReportingPeriodRepository;
import com.acme.workreport.service.PeriodService;
import com.acme.workreport.service.ScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PeriodServiceImpl implements PeriodService {

    private final ReportingPeriodRepository periods;
    private final ScheduleService schedule;
    private final ReportMapper mapper;

    @Override
    @Transactional
    public List<PeriodResponse> updateTimes(PeriodTimesRequest request) {
        List<ReportingPeriod> all = periods.findAllByOrderBySortOrderAsc();
        Map<Long, PeriodTimesRequest.Item> byId = new HashMap<>();
        request.periods().forEach(i -> byId.put(i.id(), i));
        if (byId.size() != all.size() || all.stream().anyMatch(p -> !byId.containsKey(p.getId()))) {
            throw ApiException.badRequest("INVALID_PERIODS", "Send the timings of every report.");
        }

        LocalTime prevStart = null;
        LocalTime prevSubmit = null;
        for (ReportingPeriod p : all) {
            PeriodTimesRequest.Item t = byId.get(p.getId());
            if (!t.workStart().isBefore(t.workEnd())) {
                throw ApiException.badRequest("INVALID_TIMES", p.getName() + ": the report time must end after it starts.");
            }
            if (t.submissionTime().isBefore(t.workEnd())) {
                throw ApiException.badRequest("INVALID_TIMES", p.getName() + ": the lock and submit time cannot be before the report time ends.");
            }
            if (prevStart != null && (!t.workStart().isAfter(prevStart) || !t.submissionTime().isAfter(prevSubmit))) {
                throw ApiException.badRequest("INVALID_TIMES", p.getName() + " must start and lock after the report before it.");
            }
            prevStart = t.workStart();
            prevSubmit = t.submissionTime();
        }

        guardToday(all, byId);

        for (ReportingPeriod p : all) {
            PeriodTimesRequest.Item t = byId.get(p.getId());
            p.setWorkStart(t.workStart());
            p.setWorkEnd(t.workEnd());
            p.setSubmissionTime(t.submissionTime());
        }
        return periods.saveAll(all).stream().map(mapper::toResponse).toList();
    }

    /** A report that already locked today must never reopen, and a running report must not be cut off by an edit. */
    private void guardToday(List<ReportingPeriod> all, Map<Long, PeriodTimesRequest.Item> byId) {
        LocalDate today = schedule.today();
        if (!schedule.isWorkingDay(today)) {
            return;
        }
        Instant now = schedule.now();
        for (ReportingPeriod p : all) {
            PeriodTimesRequest.Item t = byId.get(p.getId());
            boolean changed = !t.workStart().equals(p.getWorkStart()) || !t.workEnd().equals(p.getWorkEnd())
                    || !t.submissionTime().equals(p.getSubmissionTime());
            if (!changed) {
                continue;
            }
            boolean wasClosed = !now.isBefore(at(today, p.getSubmissionTime()));
            boolean willBeClosed = !now.isBefore(at(today, t.submissionTime()));
            if (wasClosed && !willBeClosed) {
                throw ApiException.conflict("WOULD_REOPEN", p.getName() + " already locked today and cannot reopen. "
                        + "Use a lock time that has already passed, or change it after midnight.");
            }
            if (!wasClosed && willBeClosed) {
                throw ApiException.conflict("TIME_PASSED", "The new lock time for " + p.getName()
                        + " has already passed today. Choose a later time.");
            }
        }
    }

    private Instant at(LocalDate date, LocalTime time) {
        return ZonedDateTime.of(date, time, schedule.zone()).toInstant();
    }
}
