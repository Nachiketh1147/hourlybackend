package com.acme.workreport.whatsapp;

public final class RetryPolicy {

    private RetryPolicy() {
    }

    /** Exponential backoff: initial, 2x, 4x... capped at max. {@code attempt} is the 1-based number of the attempt that just failed. */
    public static long backoffSeconds(int attempt, long initialSeconds, long maxSeconds) {
        int exponent = Math.min(Math.max(attempt - 1, 0), 20);
        long delay = initialSeconds * (1L << exponent);
        return Math.min(delay, maxSeconds);
    }
}
