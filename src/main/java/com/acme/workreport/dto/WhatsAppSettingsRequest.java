package com.acme.workreport.dto;

import com.acme.workreport.domain.RecipientType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record WhatsAppSettingsRequest(@NotNull RecipientType recipientType,
                                      @NotBlank @Size(max = 64) String recipient,
                                      @NotBlank @Size(max = 120) String addressee,
                                      @NotBlank @Size(max = 120) String teamName) {
}
