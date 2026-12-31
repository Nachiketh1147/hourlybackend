package com.acme.workreport.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(@NotBlank String currentPassword,
                                    @NotBlank @Size(min = 10, max = 100, message = "must be 10 to 100 characters") String newPassword) {
}
