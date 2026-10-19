package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.entity.VerificationJobFailureCategory;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Random;
import java.util.concurrent.TimeoutException;

/**
 * Enterprise exponential backoff, jitter, and failure classification engine (Module 26).
 */
@Slf4j
@Component
@Getter
@Setter
public class VerificationRetryPolicy {

    private final long initialDelayMs;
    private final double backoffMultiplier;
    private final long maxDelayMs;
    private final double jitterFactor;
    private final int defaultMaxAttempts;
    private final Clock clock;
    private final Random random;

    @org.springframework.beans.factory.annotation.Autowired
    public VerificationRetryPolicy(
            @Value("${hirr.verification.jobs.initial-delay-ms:5000}") long initialDelayMs,
            @Value("${hirr.verification.jobs.backoff-multiplier:2.0}") double backoffMultiplier,
            @Value("${hirr.verification.jobs.max-delay-ms:900000}") long maxDelayMs,
            @Value("${hirr.verification.jobs.jitter-factor:0.2}") double jitterFactor,
            @Value("${hirr.verification.jobs.max-attempts:5}") int defaultMaxAttempts
    ) {
        this(initialDelayMs, backoffMultiplier, maxDelayMs, jitterFactor, defaultMaxAttempts, Clock.systemDefaultZone());
    }

    public VerificationRetryPolicy() {
        this(5000L, 2.0, 900000L, 0.2, 5, Clock.systemDefaultZone());
    }

    public VerificationRetryPolicy(
            long initialDelayMs,
            double backoffMultiplier,
            long maxDelayMs,
            double jitterFactor,
            int defaultMaxAttempts,
            Clock clock
    ) {
        this.initialDelayMs = Math.max(100, initialDelayMs);
        this.backoffMultiplier = Math.max(1.0, backoffMultiplier);
        this.maxDelayMs = Math.max(this.initialDelayMs, maxDelayMs);
        this.jitterFactor = Math.max(0.0, Math.min(1.0, jitterFactor));
        this.defaultMaxAttempts = Math.max(1, defaultMaxAttempts);
        this.clock = clock != null ? clock : Clock.systemDefaultZone();
        this.random = new SecureRandom();
    }

    /**
     * Calculates the next backoff delay in milliseconds with overflow protection and jitter.
     */
    public long calculateNextDelayMs(int completedAttempts) {
        if (completedAttempts <= 0) {
            return initialDelayMs;
        }

        // Safeguard against double overflow when completedAttempts is large
        double rawDelay;
        if (completedAttempts > 30) {
            rawDelay = maxDelayMs;
        } else {
            rawDelay = initialDelayMs * Math.pow(backoffMultiplier, completedAttempts);
        }

        long cappedDelay = Math.min((long) rawDelay, maxDelayMs);

        // Apply pseudo-random jitter: delay +/- (delay * jitterFactor)
        if (jitterFactor > 0.0) {
            double jitterRange = cappedDelay * jitterFactor;
            double randomOffset = (random.nextDouble() * 2 - 1) * jitterRange;
            cappedDelay = Math.max(initialDelayMs, (long) (cappedDelay + randomOffset));
        }

        return Math.min(cappedDelay, maxDelayMs);
    }

    /**
     * Calculates the next eligible execution timestamp.
     */
    public LocalDateTime calculateNextScheduledAt(int completedAttempts) {
        long delayMs = calculateNextDelayMs(completedAttempts);
        return LocalDateTime.now(clock).plusNanos(delayMs * 1_000_000);
    }

    /**
     * Classifies an exception into recoverable vs permanent categories.
     */
    public VerificationJobFailureCategory classifyFailure(Throwable throwable) {
        if (throwable == null) {
            return VerificationJobFailureCategory.FATAL_SYSTEM;
        }

        Throwable root = getRootCause(throwable);

        // 1. Permanent Validation / Not Found / Bad Request
        if (throwable instanceof BadRequestException
                || root instanceof BadRequestException
                || throwable instanceof ResourceNotFoundException
                || root instanceof ResourceNotFoundException
                || throwable instanceof IllegalArgumentException
                || root instanceof IllegalArgumentException) {
            return VerificationJobFailureCategory.PERMANENT_VALIDATION;
        }

        // 2. Permanent Security / Access Denied
        if (throwable instanceof AccessDeniedException
                || root instanceof AccessDeniedException
                || throwable instanceof SecurityException
                || root instanceof SecurityException) {
            return VerificationJobFailureCategory.PERMANENT_AUTHORIZATION;
        }

        // 3. Permanent Business State / Workflow Rejection
        if (throwable instanceof IllegalStateException
                || root instanceof IllegalStateException) {
            return VerificationJobFailureCategory.PERMANENT_BUSINESS_RULE;
        }

        // 4. Transient Network / Timeout
        if (throwable instanceof SocketTimeoutException
                || root instanceof SocketTimeoutException
                || throwable instanceof TimeoutException
                || root instanceof TimeoutException) {
            return VerificationJobFailureCategory.TRANSIENT_TIMEOUT;
        }

        if (throwable instanceof ConnectException
                || root instanceof ConnectException) {
            return VerificationJobFailureCategory.TRANSIENT_NETWORK;
        }

        // 5. Transient Database / Locking
        if (throwable instanceof TransientDataAccessException
                || root instanceof TransientDataAccessException
                || (root.getMessage() != null && root.getMessage().toLowerCase().contains("deadlock"))
                || (root.getMessage() != null && root.getMessage().toLowerCase().contains("lock timeout"))) {
            return VerificationJobFailureCategory.TRANSIENT_DATABASE;
        }

        // Default: if message hints at rate limiting
        if (throwable.getMessage() != null && throwable.getMessage().contains("429")) {
            return VerificationJobFailureCategory.TRANSIENT_RATE_LIMIT;
        }

        return VerificationJobFailureCategory.FATAL_SYSTEM;
    }

    public boolean isRecoverable(Throwable throwable) {
        return classifyFailure(throwable).isRecoverable();
    }

    private Throwable getRootCause(Throwable t) {
        Throwable cause = t;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }
}
