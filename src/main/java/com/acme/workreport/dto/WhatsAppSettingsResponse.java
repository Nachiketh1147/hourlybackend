package com.acme.workreport.dto;

import com.acme.workreport.domain.RecipientType;

import java.time.Instant;

public record WhatsAppSettingsResponse(RecipientType recipientType, String recipient, String addressee, String teamName, Instant updatedAt) {
}
