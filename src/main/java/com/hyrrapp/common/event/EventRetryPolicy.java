package com.hyrrapp.common.event;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Retry and Backoff Policy for Event Consumer Execution (Module 15).
 * Differentiates transient infrastructure failures from permanent contract/business violations.
 */
@Component
@RequiredArgsConstructor
public class EventRetryPolicy {

    private final HyrrAppEventProperties properties;

    /**
     * Determines whether an exception indicates a transient failure that should be retried.
     */
    public boolean isRetryable(Throwable ex) {
        if (ex == null) return false;

        // Permanent failures must NOT be retried
        if (ex instanceof IllegalArgumentException ||
                ex instanceof NullPointerException ||
                ex instanceof jakarta.validation.ValidationException ||
                ex instanceof com.hyrrapp.common.exception.ResourceNotFoundException ||
                ex instanceof org.springframework.security.access.AccessDeniedException) {
            return false;
        }

        // Database lock contention, network timeouts, and transient connection drops are retryable
        return true;
    }

    /**
     * Calculates exponential backoff duration with randomized jitter (±10%).
     */
    public Duration calculateBackoff(int attempt) {
        long initialMs = properties != null ? properties.getInitialRetryBackoffMs() : 100;
        double multiplier = properties != null ? properties.getBackoffMultiplier() : 2.0;
        long maxMs = properties != null ? properties.getMaxRetryBackoffMs() : 3000;

        long baseMs = (long) (initialMs * Math.pow(multiplier, Math.max(0, attempt - 1)));
        baseMs = Math.min(baseMs, maxMs);

        // Add ±10% jitter
        long jitterDelta = Math.max(1, (long) (baseMs * 0.10));
        long jitter = ThreadLocalRandom.current().nextLong(-jitterDelta, jitterDelta + 1);
        long finalMs = Math.max(10, baseMs + jitter);

        return Duration.ofMillis(finalMs);
    }

    public int getMaxAttempts() {
        return properties != null ? properties.getMaxRetryAttempts() : 3;
    }
}
