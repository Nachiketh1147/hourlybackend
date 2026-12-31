package com.acme.workreport.dto;

import java.time.Instant;

public record DeliveryAttemptResponse(int attemptNo, int chunkIndex, boolean success, Integer httpStatus,
                                      String whatsappMessageId, String errorMessage, Instant createdAt) {
}
