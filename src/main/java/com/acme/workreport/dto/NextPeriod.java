package com.acme.workreport.dto;

import java.time.Instant;
import java.time.LocalDate;

public record NextPeriod(Long periodId, String code, String name, LocalDate date, Instant opensAt, Instant deadline) {
}
