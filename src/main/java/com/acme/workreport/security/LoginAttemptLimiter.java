package com.acme.workreport.security;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory brute-force protection: too many failures per account within the window locks logins temporarily. */
@Component
@RequiredArgsConstructor
public class LoginAttemptLimiter {

    private final AppProperties props;
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public void checkAllowed(String key) {
        Deque<Instant> q = failures.get(key);
        if (q == null) {
            return;
        }
        synchronized (q) {
            prune(q, Instant.now());
            if (q.size() >= props.getSecurity().getMaxFailedLogins()) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS",
                        "Too many failed sign-in attempts. Try again in a few minutes.");
            }
        }
    }

    public void recordFailure(String key) {
        Deque<Instant> q = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            Instant now = Instant.now();
            prune(q, now);
            q.addLast(now);
        }
    }

    public void reset(String key) {
        failures.remove(key);
    }

    private void prune(Deque<Instant> q, Instant now) {
        Instant cutoff = now.minus(Duration.ofMinutes(props.getSecurity().getLockoutMinutes()));
        while (!q.isEmpty() && q.peekFirst().isBefore(cutoff)) {
            q.removeFirst();
        }
    }
}
