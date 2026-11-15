package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.concurrent.ThreadLocalRandom;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetryPolicyConfigDto {

    private String channel;
    private int maxAttempts;
    private long initialDelayMs;
    private double multiplier;
    private long maxDelayMs;
    private boolean jitterEnabled;

    public void validate() {
        if (channel == null || channel.isBlank()) {
            throw new IllegalArgumentException("Channel is required");
        }
        if (maxAttempts <= 0 || maxAttempts > 20) {
            throw new IllegalArgumentException("maxAttempts must be between 1 and 20");
        }
        if (initialDelayMs <= 0) {
            throw new IllegalArgumentException("initialDelayMs must be positive");
        }
        if (multiplier < 1.0 || multiplier > 10.0) {
            throw new IllegalArgumentException("multiplier must be between 1.0 and 10.0");
        }
        if (maxDelayMs < initialDelayMs) {
            throw new IllegalArgumentException("maxDelayMs cannot be less than initialDelayMs");
        }
    }

    public long calculateDelayMs(int attemptNumber) {
        if (attemptNumber <= 1) {
            return applyJitter(initialDelayMs);
        }
        double calculated = initialDelayMs * Math.pow(multiplier, attemptNumber - 1);
        long bounded = (long) Math.min(calculated, (double) maxDelayMs);
        return applyJitter(bounded);
    }

    private long applyJitter(long baseDelay) {
        if (!jitterEnabled || baseDelay <= 0) {
            return baseDelay;
        }
        // Apply +/- 15% random jitter to avoid thundering herd
        double jitterFactor = ThreadLocalRandom.current().nextDouble(-0.15, 0.15);
        long jittered = Math.round(baseDelay * (1.0 + jitterFactor));
        return Math.max(10L, jittered);
    }
}

