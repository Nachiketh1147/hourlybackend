package com.acme.workreport.dto;

import com.acme.workreport.domain.Role;

public record MeResponse(String email, String name, Role role, boolean mustChangePassword) {
}
