package com.acme.workreport.dto;

import com.acme.workreport.domain.Role;

import java.time.Instant;

public record LoginResponse(String token, Instant expiresAt, Role role, String name, String email, boolean mustChangePassword) {
}
