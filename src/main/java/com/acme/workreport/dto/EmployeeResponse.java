package com.acme.workreport.dto;

import java.time.Instant;

public record EmployeeResponse(Long id, String name, String email, boolean active, Instant createdAt) {
}
