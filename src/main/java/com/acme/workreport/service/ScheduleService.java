package com.acme.workreport.service;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.ReportingPeriod;
import com.acme.workreport.repository.ReportingPeriodRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The only place that decides which periods exist on a day, when they open and close, and which days are working days.
 * A period accepts submissions in [opensAt, closesAt); closesAt is also the automatic WhatsApp submission time.
 */
@Service
@RequiredArgsConstructor
public class ScheduleService {

    private static final int LOOKAHEAD_DAYS = 370;

    private final ReportingPeriodRepository periods;
    private final AppProperties props;
    private final Clock clock;

    public record PeriodWindow(ReportingPeriod period, LocalDate date, ZonedDateTime opensAt, ZonedDateTime closesAt) {
        public boolean isOpen(Instant now) {
            return !now.isBefore(opensAt.toInstant()) && now.isBefore(closesAt.toInstant());
        }

        public boolean isClosed(Instant now) {
            return !now.isBefore(closesAt.toInstant());
        }
    }

    public ZoneId zone() {
        return props.zone();
    }

    public Instant now() {
        return clock.instant();
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Oldest date that history screens and filters may show (today and the 6 days before it by default). */
    public LocalDate historyStart() {
        return today().minusDays(props.getSchedule().getHistoryDays() - 1L);
    }

    /** Raises {@code from} to the history window if it is empty or older than the window. */
    public LocalDate clampToHistory(LocalDate from) {
        LocalDate min = historyStart();
        return from == null || from.isBefore(min) ? min : from;
    }

    public boolean isWorkingDay(LocalDate date) {
        AppProperties.Schedule s = props.getSchedule();
        return s.getWorkingDays().contains(date.getDayOfWeek()) && !s.getHolidays().contains(date);
    }

    public LocalDate nextWorkingDayAfter(LocalDate date) {
        LocalDate d = date.plusDays(1);
        for (int i = 0; i < LOOKAHEAD_DAYS && !isWorkingDay(d); i++) {
            d = d.plusDays(1);
        }
        return d;
    }

    /** All windows of a date in period order; empty on non-working days. */
    public List<PeriodWindow> windowsFor(LocalDate date) {
        if (!isWorkingDay(date)) {
            return List.of();
        }
        List<PeriodWindow> out = new ArrayList<>();
        for (ReportingPeriod p : periods.findAllByOrderBySortOrderAsc()) {
            out.add(new PeriodWindow(p, date,
                    ZonedDateTime.of(date, p.getWorkStart(), zone()),
                    ZonedDateTime.of(date, p.getSubmissionTime(), zone())));
        }
        return out;
    }

    public Optional<PeriodWindow> windowFor(LocalDate date, Long periodId) {
        return windowsFor(date).stream().filter(w -> w.period().getId().equals(periodId)).findFirst();
    }

    public List<PeriodWindow> openWindows(Instant now) {
        return windowsFor(LocalDate.ofInstant(now, zone())).stream().filter(w -> w.isOpen(now)).toList();
    }

    /** The next window (today or a later working day) that has not opened yet. */
    public Optional<PeriodWindow> nextToOpen(Instant now) {
        LocalDate d = LocalDate.ofInstant(now, zone());
        for (int i = 0; i < LOOKAHEAD_DAYS; i++) {
            for (PeriodWindow w : windowsFor(d)) {
                if (now.isBefore(w.opensAt().toInstant())) {
                    return Optional.of(w);
                }
            }
            d = d.plusDays(1);
        }
        return Optional.empty();
    }

    /** The next automatic WhatsApp submission (the earliest deadline still in the future). */
    public Optional<PeriodWindow> nextSubmission(Instant now) {
        LocalDate d = LocalDate.ofInstant(now, zone());
        for (int i = 0; i < LOOKAHEAD_DAYS; i++) {
            for (PeriodWindow w : windowsFor(d)) {
                if (now.isBefore(w.closesAt().toInstant())) {
                    return Optional.of(w);
                }
            }
            d = d.plusDays(1);
        }
        return Optional.empty();
    }
}
