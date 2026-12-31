package com.acme.workreport.dto;

import com.acme.workreport.domain.SubmissionStatus;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

/** Today's board for the admin: one column per report period, one row per active employee. */
public record LiveResponse(Instant serverTime,
                           String timezone,
                           boolean workingDay,
                           List<LivePeriod> periods,
                           List<LiveEmployee> employees) {

    /** Timings of one report today, with the delivery status of its WhatsApp message once it has locked. */
    public record LivePeriod(Long periodId, String code, String name, Instant opensAt, Instant deadline,
                             LocalTime workStart, LocalTime workEnd,
                             String state, int submitted, int missed, int pending, int total,
                             SubmissionStatus whatsappStatus, Instant whatsappSentAt) {
    }

    public record LiveEmployee(Long employeeId, String name, String email, List<LiveCell> cells) {
    }

    /** status: SUBMITTED, MISSED, PENDING (open, not yet submitted), UPCOMING (not open yet) or NA (joined after the deadline). */
    public record LiveCell(Long periodId, String status, Instant submittedAt, String workDescription) {
    }
}
