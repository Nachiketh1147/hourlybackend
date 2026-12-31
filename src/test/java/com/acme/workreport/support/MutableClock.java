package com.acme.workreport.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Test clock that can be moved to any moment, so deadlines can be tested to the second. */
public class MutableClock extends Clock {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private volatile Instant instant;
    private final ZoneId zone;

    public MutableClock(Instant instant, ZoneId zone) {
        this.instant = instant;
        this.zone = zone;
    }

    /** Sets the time as an IST wall-clock moment, e.g. at(2026, 12, 18, 11, 44, 59). */
    public void at(int year, int month, int day, int hour, int minute, int second) {
        this.instant = ZonedDateTime.of(year, month, day, hour, minute, second, 0, IST).toInstant();
    }

    public void advance(Duration d) {
        this.instant = this.instant.plus(d);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new MutableClock(instant, zone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}
