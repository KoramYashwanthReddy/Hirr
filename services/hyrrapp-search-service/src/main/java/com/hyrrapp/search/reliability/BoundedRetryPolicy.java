package com.hyrrapp.search.reliability;

import lombok.Builder;
import lombok.Getter;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Bounded exponential backoff retry policy with randomized full jitter (Module 48).
 * Enforces strict attempt limits, ceiling backoffs, and cumulative budget guards
 * to prevent retry storms and cascading dependency failures.
 */
@Getter
@Builder(toBuilder = true)
public class BoundedRetryPolicy {

    @Builder.Default
    private final int maxAttempts = 3;

    @Builder.Default
    private final long initialBackoffMs = 50L;

    @Builder.Default
    private final long maxBackoffMs = 500L;

    @Builder.Default
    private final double backoffMultiplier = 2.0;

    @Builder.Default
    private final double jitterFactor = 0.25;

    @Builder.Default
    private final long totalBudgetMs = 2000L;

    /**
     * Default production-grade bounded retry policy.
     */
    public static BoundedRetryPolicy standard() {
        return BoundedRetryPolicy.builder().build();
    }

    /**
     * Minimal immediate retry policy for fast testing or low-latency lookups.
     */
    public static BoundedRetryPolicy fastTest() {
        return BoundedRetryPolicy.builder()
                .maxAttempts(2)
                .initialBackoffMs(5L)
                .maxBackoffMs(20L)
                .backoffMultiplier(1.5)
                .jitterFactor(0.1)
                .totalBudgetMs(200L)
                .build();
    }

    /**
     * Calculates the jittered backoff interval in milliseconds for a given attempt index (1-based).
     *
     * @param attempt current attempt number (e.g. 1 for first retry)
     * @return randomized backoff interval in milliseconds
     */
    public long calculateBackoffMs(int attempt) {
        if (attempt <= 0) {
            return initialBackoffMs;
        }

        // Exponential backoff base calculation
        double unclippedBackoff = initialBackoffMs * Math.pow(backoffMultiplier, attempt - 1);
        double boundedBase = Math.min(unclippedBackoff, (double) maxBackoffMs);

        // Apply randomized jitter: boundedBase * (1 - jitterFactor + 2 * jitterFactor * rand)
        double jitterMin = 1.0 - jitterFactor;
        double jitterSpan = 2.0 * jitterFactor;
        double randomMultiplier = jitterMin + (ThreadLocalRandom.current().nextDouble() * jitterSpan);

        long calculatedDelay = Math.round(boundedBase * randomMultiplier);
        return Math.max(1L, Math.min(calculatedDelay, maxBackoffMs));
    }

    /**
     * Evaluates whether a subsequent attempt is permitted given current attempt count and elapsed time.
     *
     * @param attempt completed attempt count (1-based)
     * @param elapsedMs total time elapsed in milliseconds since operation start
     * @return true if another attempt is within bounds
     */
    public boolean canRetry(int attempt, long elapsedMs) {
        if (attempt >= maxAttempts) {
            return false;
        }
        long estimatedDelay = calculateBackoffMs(attempt);
        return (elapsedMs + estimatedDelay) <= totalBudgetMs;
    }
}

