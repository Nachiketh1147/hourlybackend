package com.acme.workreport.domain;

public enum SubmissionStatus {
    /** Snapshot built, waiting for the first delivery attempt. */
    PENDING,
    /** Claimed by a worker; delivery running. */
    IN_PROGRESS,
    /** WhatsApp confirmed every message part (message ids received). */
    SENT,
    /** Last attempt failed; a retry is scheduled. */
    FAILED,
    /** Retry budget used up; an admin may trigger a manual retry. */
    EXHAUSTED,
    /** Development mode: message built and logged, nothing was sent to WhatsApp. */
    DRY_RUN;

    public boolean isTerminal() {
        return this == SENT || this == DRY_RUN;
    }
}
