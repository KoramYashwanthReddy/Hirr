package com.hyrrapp.modules.recruitment.consumer;

import lombok.Getter;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Bounded exponential backoff retry policy with randomized jitter and failure classification (Module 30).
 */
@Component
@Getter
public class ConsumerRetryPolicy {

    public static final int DEFAULT_MAX_RETRIES = 3;
    public static final Duration DEFAULT_INITIAL_BACKOFF = Duration.ofSeconds(2);
    public static final double DEFAULT_MULTIPLIER = 2.0;
    public static final Duration DEFAULT_MAX_BACKOFF = Duration.ofMinutes(2);

    private final int maxRetries;
    private final Duration initialBackoff;
    private final double backoffMultiplier;
    private final Duration maxBackoff;

    public ConsumerRetryPolicy() {
        this(DEFAULT_MAX_RETRIES, DEFAULT_INITIAL_BACKOFF, DEFAULT_MULTIPLIER, DEFAULT_MAX_BACKOFF);
    }

    public ConsumerRetryPolicy(int maxRetries, Duration initialBackoff, double backoffMultiplier, Duration maxBackoff) {
        this.maxRetries = maxRetries;
        this.initialBackoff = initialBackoff;
        this.backoffMultiplier = backoffMultiplier;
        this.maxBackoff = maxBackoff;
    }

    /**
     * Determines whether an error is transient (retryable) or a permanent/poison error.
     */
    public boolean isTransient(Throwable ex) {
        if (ex == null) return true;
        if (ex instanceof IllegalArgumentException ||
                ex instanceof jakarta.validation.ValidationException ||
                ex instanceof com.fasterxml.jackson.core.JsonProcessingException ||
                ex instanceof SecurityException) {
            return false;
        }
        return true;
    }

    /**
     * Computes next backoff duration with randomized jitter for the given attempt count.
     */
    public Duration calculateBackoff(int attempt) {
        if (attempt <= 1) {
            return addJitter(initialBackoff);
        }
        double calculatedMillis = initialBackoff.toMillis() * Math.pow(backoffMultiplier, attempt - 1);
        long cappedMillis = Math.min((long) calculatedMillis, maxBackoff.toMillis());
        return addJitter(Duration.ofMillis(cappedMillis));
    }

    private Duration addJitter(Duration base) {
        long millis = base.toMillis();
        // 20% randomized jitter: [0.8 * millis, 1.2 * millis]
        long min = (long) (millis * 0.8);
        long max = (long) (millis * 1.2);
        long jittered = ThreadLocalRandom.current().nextLong(min, max + 1);
        return Duration.ofMillis(Math.max(jittered, 100));
    }
}

