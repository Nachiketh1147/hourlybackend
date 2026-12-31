package com.acme.workreport.dto;

import com.acme.workreport.domain.ReportStatus;

import java.time.Instant;

/** One reporting period on today's timeline. */
public record TimelineEntry(Long periodId,
                            String code,
                            String name,
                            Instant opensAt,
                            Instant deadline,
                            String state,
                            ReportStatus reportStatus,
                            ReportResponse report) {
    public static final String UPCOMING = "UPCOMING";
    public static final String OPEN = "OPEN";
    public static final String CLOSED = "CLOSED";
}
