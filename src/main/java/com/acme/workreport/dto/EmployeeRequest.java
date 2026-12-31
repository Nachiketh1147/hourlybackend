package com.acme.workreport.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmployeeRequest(@NotBlank @Size(max = 120) String name,
                              @NotBlank @Email @Size(max = 254) String email) {
}
