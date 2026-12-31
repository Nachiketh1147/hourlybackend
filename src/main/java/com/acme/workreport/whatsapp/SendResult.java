
package com.acme.workreport.whatsapp;

/**
 * Outcome of one message part.
 * success is true only when WhatsApp confirmed acceptance
 * (a message id came back) or in DRY_RUN mode, where dryRun
 * is also true and nothing was sent.
 */
public record SendResult(
        boolean success,
        boolean dryRun,
        String messageId,
        Integer httpStatus,
        String error
) {

    public static SendResult accepted(String messageId, int httpStatus) {
        return new SendResult(true, false, messageId, httpStatus, null);
    }

    // Renamed from dryRun() to avoid conflict with record accessor.
    public static SendResult createDryRun() {
        return new SendResult(true, true, null, null, null);
    }

    public static SendResult failure(Integer httpStatus, String error) {
        return new SendResult(false, false, null, httpStatus, error);
    }
}
