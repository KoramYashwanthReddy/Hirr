package com.hyrrapp.modules.support.job.service;

import com.hyrrapp.modules.support.job.entity.JobRetryPolicyEntity;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

@Component
public class RetryPolicyEngine {

    private final Random random = new Random();

    public static final Set<String> DEFAULT_RETRYABLE_CATEGORIES = Set.of(
            "TIMEOUT",
            "PROVIDER_UNAVAILABLE",
            "CONNECTION_RESET",
            "RATE_LIMITED",
            "DATABASE_CONNECTIVITY"
    );

    public static final Set<String> DEFAULT_TERMINAL_CATEGORIES = Set.of(
            "INVALID_PAYLOAD",
            "UNSUPPORTED_JOB_TYPE",
            "INVALID_RECIPIENT",
            "AUTHORIZATION_FAILURE",
            "POLICY_SUPPRESSED",
            "MISSING_ENTITY"
    );

    public boolean isRetryable(String errorCategory, JobRetryPolicyEntity policy) {
        if (errorCategory == null || errorCategory.isBlank()) {
            return false;
        }
        if (DEFAULT_TERMINAL_CATEGORIES.contains(errorCategory)) {
            return false;
        }
        if (policy != null && policy.getRetryableErrorCategories() != null) {
            Set<String> categories = new HashSet<>(Arrays.asList(policy.getRetryableErrorCategories().split(",")));
            if (categories.contains(errorCategory)) {
                return true;
            }
        }
        return DEFAULT_RETRYABLE_CATEGORIES.contains(errorCategory);
    }

    public Duration calculateBackoffDelay(int attempt, JobRetryPolicyEntity policy) {
        long initialDelay = policy != null ? policy.getInitialDelaySeconds() : 5L;
        double multiplier = policy != null ? policy.getBackoffMultiplier() : 2.0;
        long maxDelay = policy != null ? policy.getMaxDelaySeconds() : 3600L;
        double jitterPercent = policy != null ? policy.getJitterPercent() : 15.0;

        // Bounded exponential delay: initialDelay * (multiplier ^ (attempt - 1))
        double computed = initialDelay * Math.pow(multiplier, Math.max(0, attempt - 1));
        long delaySeconds = Math.min((long) computed, maxDelay);

        // Apply bounded jitter: +/- jitterPercent
        if (jitterPercent > 0.0) {
            double jitterSpan = delaySeconds * (jitterPercent / 100.0);
            double jitter = (random.nextDouble() * 2.0 - 1.0) * jitterSpan; // between -span and +span
            delaySeconds = Math.max(1, Math.round(delaySeconds + jitter));
        }

        return Duration.ofSeconds(Math.min(delaySeconds, maxDelay));
    }
}

