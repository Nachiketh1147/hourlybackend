package com.acme.workreport.unit;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.*;
import com.acme.workreport.dto.SubmitReportRequest;
import com.acme.workreport.exception.ApiException;
import com.acme.workreport.mapper.ReportMapper;
import com.acme.workreport.repository.EmployeeReportRepository;
import com.acme.workreport.repository.ReportingPeriodRepository;
import com.acme.workreport.repository.WhatsAppSubmissionLogRepository;
import com.acme.workreport.service.ScheduleService;
import com.acme.workreport.service.impl.ReportServiceImpl;
import com.acme.workreport.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReportServiceImplTest {

    private ReportingPeriodRepository periodRepo;
    private EmployeeReportRepository reportRepo;
    private MutableClock clock;
    private ReportServiceImpl service;
    private Employee alice;
    private ReportingPeriod r1;

    @BeforeEach
    void setUp() {
        periodRepo = mock(ReportingPeriodRepository.class);
        reportRepo = mock(EmployeeReportRepository.class);
        r1 = new ReportingPeriod();
        r1.setId(1L);
        r1.setCode("R1");
        r1.setName("Report 1");
        r1.setWorkStart(LocalTime.of(9, 30));
        r1.setWorkEnd(LocalTime.of(11, 30));
        r1.setSubmissionTime(LocalTime.of(11, 45));
        r1.setSortOrder(1);
        when(periodRepo.findById(1L)).thenReturn(Optional.of(r1));
        when(periodRepo.findAllByOrderBySortOrderAsc()).thenReturn(List.of(r1));
        when(reportRepo.saveAndFlush(any(EmployeeReport.class))).thenAnswer(i -> i.getArgument(0));

        clock = new MutableClock(Instant.now(), MutableClock.IST);
        clock.at(2026, 12, 18, 10, 0, 0);
        ScheduleService schedule = new ScheduleService(periodRepo, new AppProperties(), clock);
        service = new ReportServiceImpl(periodRepo, reportRepo, mock(WhatsAppSubmissionLogRepository.class), schedule, new ReportMapper());

        alice = new Employee();
        alice.setId(7L);
        alice.setName("Alice");
        alice.setEmail("alice@example.com");
        alice.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void createsASubmittedReportInsideTheWindow() {
        when(reportRepo.findByEmployeeIdAndPeriodIdAndReportDate(7L, 1L, LocalDate.of(2026, 12, 18))).thenReturn(Optional.empty());

        service.submit(alice, new SubmitReportRequest(1L, "  Did things  "));

        ArgumentCaptor<EmployeeReport> saved = ArgumentCaptor.forClass(EmployeeReport.class);
        verify(reportRepo).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ReportStatus.SUBMITTED);
        assertThat(saved.getValue().getWorkDescription()).isEqualTo("Did things");
        assertThat(saved.getValue().getEmployee()).isSameAs(alice);
        assertThat(saved.getValue().getReportDate()).isEqualTo(LocalDate.of(2026, 12, 18));
    }

    @Test
    void editsTheExistingReportBeforeTheDeadline() {
        EmployeeReport existing = new EmployeeReport();
        existing.setEmployee(alice);
        existing.setPeriod(r1);
        existing.setStatus(ReportStatus.SUBMITTED);
        existing.setWorkDescription("old");
        when(reportRepo.findByEmployeeIdAndPeriodIdAndReportDate(7L, 1L, LocalDate.of(2026, 12, 18))).thenReturn(Optional.of(existing));

        service.submit(alice, new SubmitReportRequest(1L, "new"));

        assertThat(existing.getWorkDescription()).isEqualTo("new");
    }

    @Test
    void rejectsAtTheDeadlineAndNeverTouchesTheDatabase() {
        clock.at(2026, 12, 18, 11, 45, 0);
        assertThatThrownBy(() -> service.submit(alice, new SubmitReportRequest(1L, "late")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("PERIOD_CLOSED"));
        verify(reportRepo, never()).saveAndFlush(any());
        verify(reportRepo, never()).findByEmployeeIdAndPeriodIdAndReportDate(any(), any(), any());
    }

    @Test
    void rejectsEditsToAMissedReport() {
        EmployeeReport missed = new EmployeeReport();
        missed.setEmployee(alice);
        missed.setPeriod(r1);
        missed.setStatus(ReportStatus.MISSED);
        when(reportRepo.findByEmployeeIdAndPeriodIdAndReportDate(7L, 1L, LocalDate.of(2026, 12, 18))).thenReturn(Optional.of(missed));

        assertThatThrownBy(() -> service.submit(alice, new SubmitReportRequest(1L, "sneaky")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("REPORT_LOCKED"));
        verify(reportRepo, never()).saveAndFlush(any());
    }

    @Test
    void rejectsOnNonWorkingDays() {
        clock.at(2026, 12, 19, 10, 0, 0);
        assertThatThrownBy(() -> service.submit(alice, new SubmitReportRequest(1L, "weekend")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("NOT_WORKING_DAY"));
    }

    @Test
    void rejectsBeforeThePeriodOpens() {
        clock.at(2026, 12, 18, 9, 0, 0);
        assertThatThrownBy(() -> service.submit(alice, new SubmitReportRequest(1L, "early")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("PERIOD_NOT_OPEN"));
    }
}
