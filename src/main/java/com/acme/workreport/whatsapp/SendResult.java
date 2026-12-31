package com.acme.workreport.whatsapp;

/**
 * Outcome of one message part. {@code success} is true only when WhatsApp confirmed acceptance
 * (a message id came back) or in DRY_RUN mode, where {@code dryRun} is also true and nothing was sent.
 */
public record SendResult(boolean success, boolean dryRun, String messageId, Integer httpStatus, String error) {

    public static SendResult accepted(String messageId, int httpStatus) {
        return new SendResult(true, false, messageId, httpStatus, null);
    }

    public static SendResult dryRun() {
        return new SendResult(true, true, null, null, null);
    }

    public static SendResult failure(Integer httpStatus, String error) {
        return new SendResult(false, false, null, httpStatus, error);
    }
}
