package com.acme.workreport.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;
import java.util.List;

/** New timings for all reports. A report opens at workStart and locks (and is sent to WhatsApp) at submissionTime. */
public record PeriodTimesRequest(@NotEmpty @Valid List<Item> periods) {

    public record Item(@NotNull Long id, @NotNull LocalTime workStart, @NotNull LocalTime workEnd, @NotNull LocalTime submissionTime) {
    }
}
