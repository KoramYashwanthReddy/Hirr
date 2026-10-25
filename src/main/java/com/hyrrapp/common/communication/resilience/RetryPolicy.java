package com.hyrrapp.common.communication.resilience;

import com.hyrrapp.common.communication.InternalServiceException;
import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.ResourceAccessException;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Bounded exponential backoff retry policy for internal inter-service communication (Module 06).
 *
 * Invariants:
 * 1. Only retries idempotent operations (GET, PUT, DELETE, HEAD, OPTIONS) or requests with an idempotency key.
 * 2. Never retries permanent 4xx client errors (400, 401, 403, 404, 422).
 * 3. Only retries transient errors (502, 503, 504, connect timeouts, socket timeouts).
 * 4. Bounded exponential backoff with full jitter to avoid thundering herd.
 * 5. Bounded maximum attempts (default 3).
 */
@Slf4j
@Getter
@Builder
public class RetryPolicy {

    public static final int DEFAULT_MAX_ATTEMPTS = 3;
    public static final Duration DEFAULT_INITIAL_BACKOFF = Duration.ofMillis(100);
    public static final Duration DEFAULT_MAX_BACKOFF = Duration.ofMillis(1000);
    public static final double DEFAULT_BACKOFF_MULTIPLIER = 2.0;
    public static final Duration DEFAULT_MAX_OPERATION_DURATION = Duration.ofMillis(3000);

    private static final Set<Integer> RETRYABLE_STATUS_CODES = Set.of(502, 503, 504);
    private static final Set<HttpMethod> IDEMPOTENT_HTTP_METHODS = Set.of(
            HttpMethod.GET, HttpMethod.PUT, HttpMethod.DELETE, HttpMethod.HEAD, HttpMethod.OPTIONS
    );

    @Builder.Default
    private final int maxAttempts = DEFAULT_MAX_ATTEMPTS;

    @Builder.Default
    private final Duration initialBackoff = DEFAULT_INITIAL_BACKOFF;

    @Builder.Default
    private final Duration maxBackoff = DEFAULT_MAX_BACKOFF;

    @Builder.Default
    private final double backoffMultiplier = DEFAULT_BACKOFF_MULTIPLIER;

    @Builder.Default
    private final Duration maxOperationDuration = DEFAULT_MAX_OPERATION_DURATION;

    private final Random random = new Random();

    public static RetryPolicy defaultPolicy() {
        return RetryPolicy.builder().build();
    }

    /**
     * Executes the given action with bounded retries if the operation is eligible.
     */
    public <T> T executeWithRetry(String caller, String targetService, HttpMethod method, boolean hasIdempotencyKey,
                                  Supplier<T> action, InternalCommunicationMetrics metrics) {
        int attempt = 0;
        Throwable lastException = null;
        long deadlineMs = System.currentTimeMillis() + maxOperationDuration.toMillis();

        while (attempt < maxAttempts) {
            attempt++;
            try {
                return action.get();
            } catch (Throwable t) {
                lastException = t;

                boolean eligible = isRetryEligible(method, hasIdempotencyKey, t);
                if (!eligible || attempt >= maxAttempts) {
                    if (!eligible) {
                        log.debug("Operation {} on '{}' not eligible for retry on failure: {}", method, targetService, t.getMessage());
                    } else {
                        log.warn("Exhausted all {} retry attempts for call to '{}' [{}]", maxAttempts, targetService, method);
                    }
                    if (t instanceof RuntimeException re) throw re;
                    throw new RuntimeException(t);
                }

                long remainingBudgetMs = deadlineMs - System.currentTimeMillis();
                long backoffMs = computeBackoffWithJitter(attempt);

                if (remainingBudgetMs <= 0 || backoffMs > remainingBudgetMs) {
                    log.warn("Operation deadline exceeded for call to '{}' (remaining={}ms, backoff={}ms). Halting retries.",
                            targetService, remainingBudgetMs, backoffMs);
                    if (t instanceof RuntimeException re) throw re;
                    throw new RuntimeException(t);
                }

                if (metrics != null) {
                    metrics.recordRetry(caller, targetService);
                }

                log.info("Retry attempt {}/{} for {} on '{}' after {}ms backoff due to: {}",
                        attempt, maxAttempts, method, targetService, backoffMs, t.getMessage());

                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Retry interrupted for call to " + targetService, ie);
                }
            }
        }

        if (lastException instanceof RuntimeException re) throw re;
        throw new RuntimeException(lastException);
    }

    /**
     * Determines whether an error is eligible for retry.
     */
    public boolean isRetryEligible(HttpMethod method, boolean hasIdempotencyKey, Throwable throwable) {
        // Rule 1: Method must be idempotent OR explicitly marked with idempotency key
        if (!isIdempotent(method, hasIdempotencyKey)) {
            return false;
        }

        // Rule 2: Never retry CircuitBreakerOpenException or BulkheadFullException
        if (throwable instanceof CircuitBreakerOpenException || throwable instanceof BulkheadFullException) {
            return false;
        }

        // Rule 3: Inspect InternalServiceException for 4xx vs 5xx
        if (throwable instanceof InternalServiceException ise) {
            int statusCode = ise.getStatusCode().value();
            // Never retry 4xx errors
            if (statusCode >= 400 && statusCode < 500) {
                return false;
            }
            return RETRYABLE_STATUS_CODES.contains(statusCode);
        }

        // Rule 4: Transient I/O and network connectivity exceptions
        if (throwable instanceof ResourceAccessException || throwable instanceof SocketTimeoutException
                || throwable instanceof ConnectException || throwable instanceof IOException) {
            return true;
        }

        // Check root cause
        Throwable cause = throwable.getCause();
        if (cause != null && cause != throwable) {
            return isRetryEligible(method, hasIdempotencyKey, cause);
        }

        return false;
    }

    private boolean isIdempotent(HttpMethod method, boolean hasIdempotencyKey) {
        return hasIdempotencyKey || (method != null && IDEMPOTENT_HTTP_METHODS.contains(method));
    }

    private long computeBackoffWithJitter(int attempt) {
        long exponential = (long) (initialBackoff.toMillis() * Math.pow(backoffMultiplier, attempt - 1));
        long capped = Math.min(exponential, maxBackoff.toMillis());
        // Full jitter: uniformly distributed between initialBackoff and capped
        long jitter = initialBackoff.toMillis() + (long) (random.nextDouble() * (capped - initialBackoff.toMillis() + 1));
        return Math.max(initialBackoff.toMillis(), jitter);
    }
}
