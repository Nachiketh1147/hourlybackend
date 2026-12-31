package com.acme.workreport.dto;

import java.time.LocalTime;

public record PeriodResponse(Long id, String code, String name, LocalTime workStart, LocalTime workEnd, LocalTime submissionTime) {
}
