package com.acme.workreport.dto;

import com.acme.workreport.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code role} is the sign-in door being used (Admin or Employee); when present, an account of the other role is refused. */
public record LoginRequest(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 200) String password, Role role) {
}
