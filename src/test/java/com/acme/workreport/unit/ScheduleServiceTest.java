package com.acme.workreport.unit;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.ReportingPeriod;
import com.acme.workreport.repository.ReportingPeriodRepository;
import com.acme.workreport.service.ScheduleService;
import com.acme.workreport.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleServiceTest {

    private ScheduleService schedule;
    private AppProperties props;

    private static ReportingPeriod period(long id, String code, String start, String end, String submit) {
        ReportingPeriod p = new ReportingPeriod();
        p.setId(id);
        p.setCode(code);
        p.setName("Report " + id);
        p.setWorkStart(LocalTime.parse(start));
        p.setWorkEnd(LocalTime.parse(end));
        p.setSubmissionTime(LocalTime.parse(submit));
        p.setSortOrder((int) id);
        return p;
    }

    @BeforeEach
    void setUp() {
        ReportingPeriodRepository repo = Mockito.mock(ReportingPeriodRepository.class);
        Mockito.when(repo.findAllByOrderBySortOrderAsc()).thenReturn(List.of(
                period(1, "R1", "09:30", "11:30", "11:45"),
                period(2, "R2", "11:30", "13:00", "13:30"),
                period(3, "R3", "14:00", "16:00", "16:15"),
                period(4, "R4", "16:00", "18:00", "18:10")));
        props = new AppProperties();
        props.getSchedule().setHolidays(List.of(LocalDate.of(2026, 12, 25)));
        schedule = new ScheduleService(repo, props, new MutableClock(Instant.now(), MutableClock.IST));
    }

    private Instant ist(int y, int m, int d, int h, int min, int s) {
        return ZonedDateTime.of(y, m, d, h, min, s, 0, MutableClock.IST).toInstant();
    }

    @Test
    void windowIsOpenFromStartUntilButExcludingTheDeadline() {
        var r1 = schedule.windowsFor(LocalDate.of(2026, 12, 18)).get(0);
        assertThat(r1.isOpen(ist(2026, 12, 18, 9, 29, 59))).isFalse();
        assertThat(r1.isOpen(ist(2026, 12, 18, 9, 30, 0))).isTrue();
        assertThat(r1.isOpen(ist(2026, 12, 18, 11, 44, 59))).isTrue();
        assertThat(r1.isOpen(ist(2026, 12, 18, 11, 45, 0))).isFalse();
        assertThat(r1.isClosed(ist(2026, 12, 18, 11, 45, 0))).isTrue();
    }

    @Test
    void weekendsAndConfiguredHolidaysHaveNoWindows() {
        assertThat(schedule.windowsFor(LocalDate.of(2026, 12, 19))).isEmpty(); // Saturday
        assertThat(schedule.windowsFor(LocalDate.of(2026, 12, 20))).isEmpty(); // Sunday
        assertThat(schedule.windowsFor(LocalDate.of(2026, 12, 25))).isEmpty(); // holiday
        assertThat(schedule.windowsFor(LocalDate.of(2026, 12, 18))).hasSize(4);
    }

    @Test
    void windowsUseIndiaTimeRegardlessOfServerTimezone() {
        var r1 = schedule.windowsFor(LocalDate.of(2026, 12, 18)).get(0);
        assertThat(r1.closesAt().toInstant()).isEqualTo(Instant.parse("2026-12-18T06:15:00Z")); // 11:45 IST = 06:15 UTC
    }

    @Test
    void nextSubmissionSkipsWeekendsAndHolidays() {
        var next = schedule.nextSubmission(ist(2026, 12, 18, 18, 11, 0)).orElseThrow();
        assertThat(next.date()).isEqualTo(LocalDate.of(2026, 12, 21)); // Monday
        assertThat(next.period().getCode()).isEqualTo("R1");

        var afterHoliday = schedule.nextSubmission(ist(2026, 12, 24, 18, 11, 0)).orElseThrow();
        assertThat(afterHoliday.date()).isEqualTo(LocalDate.of(2026, 12, 28)); // 25th holiday, then weekend
    }

    @Test
    void openWindowsOverlapBetween1130And1145() {
        assertThat(schedule.openWindows(ist(2026, 12, 18, 11, 40, 0))).extracting(w -> w.period().getCode()).containsExactly("R1", "R2");
        assertThat(schedule.openWindows(ist(2026, 12, 18, 13, 45, 0))).isEmpty(); // lunch gap
        assertThat(schedule.openWindows(ist(2026, 12, 18, 16, 10, 0))).extracting(w -> w.period().getCode()).containsExactly("R3", "R4");
    }
}
