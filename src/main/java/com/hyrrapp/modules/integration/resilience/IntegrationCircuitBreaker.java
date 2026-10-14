package com.hyrrapp.modules.integration.resilience;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Thread-safe, non-blocking circuit breaker implementation.
 * States:
 * - CLOSED: Normal operation. Track failures. When consecutiveFailures >= threshold -> OPEN.
 * - OPEN: Fast-fail calls with CircuitBreakerOpenException. After openDuration -> HALF_OPEN.
 * - HALF_OPEN: Allow bounded probe calls (halfOpenPermits). If all succeed -> CLOSED. If any fail -> OPEN.
 */
@Slf4j
public class IntegrationCircuitBreaker {

    private final String key;
    private final CircuitBreakerConfig config;

    private final AtomicReference<CircuitState> state = new AtomicReference<>(CircuitState.CLOSED);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicInteger halfOpenTrialCount = new AtomicInteger(0);
    private final AtomicInteger halfOpenSuccessCount = new AtomicInteger(0);

    private final AtomicLong totalCalls = new AtomicLong(0);
    private final AtomicLong successfulCalls = new AtomicLong(0);
    private final AtomicLong failedCalls = new AtomicLong(0);
    private final AtomicLong rejectedCalls = new AtomicLong(0);

    private volatile Instant lastStateTransitionTime = Instant.now();
    private volatile Instant lastFailureTime = null;

    public IntegrationCircuitBreaker(String key, CircuitBreakerConfig config) {
        this.key = key;
        this.config = config != null ? config : CircuitBreakerConfig.defaultConfig();
    }

    public String getKey() {
        return key;
    }

    public CircuitState getState() {
        checkOpenStateExpiry();
        return state.get();
    }

    /**
     * Executes a supplier under circuit breaker protection.
     */
    public <T> T execute(Supplier<T> action) {
        acquirePermission();
        try {
            T result = action.get();
            onSuccess();
            return result;
        } catch (Throwable t) {
            onFailure(t);
            throw t;
        }
    }

    /**
     * Checks permission to execute. Fast-fails if OPEN.
     */
    public void acquirePermission() {
        checkOpenStateExpiry();
        CircuitState currentState = state.get();

        if (currentState == CircuitState.OPEN) {
            rejectedCalls.incrementAndGet();
            Duration remaining = getRemainingOpenDuration();
            throw new CircuitBreakerOpenException(key, remaining);
        }

        if (currentState == CircuitState.HALF_OPEN) {
            int currentTrials = halfOpenTrialCount.incrementAndGet();
            if (currentTrials > config.getHalfOpenPermits()) {
                // Exceeded trial permits while in half-open
                rejectedCalls.incrementAndGet();
                throw new CircuitBreakerOpenException(key, Duration.ofSeconds(5));
            }
        }

        totalCalls.incrementAndGet();
    }

    /**
     * Record a successful invocation.
     */
    public void onSuccess() {
        successfulCalls.incrementAndGet();
        CircuitState currentState = state.get();

        if (currentState == CircuitState.HALF_OPEN) {
            int successes = halfOpenSuccessCount.incrementAndGet();
            if (successes >= config.getHalfOpenPermits()) {
                transitionTo(CircuitState.CLOSED);
            }
        } else if (currentState == CircuitState.CLOSED) {
            consecutiveFailures.set(0);
        }
    }

    /**
     * Record a failed invocation.
     */
    public void onFailure(Throwable t) {
        failedCalls.incrementAndGet();
        lastFailureTime = Instant.now();
        CircuitState currentState = state.get();

        if (currentState == CircuitState.HALF_OPEN) {
            // In half-open, any failure immediately trips back to OPEN
            log.warn("Circuit [{}] trial probe failed with {}. Tripping back to OPEN.", key, t != null ? t.getClass().getSimpleName() : "unknown");
            transitionTo(CircuitState.OPEN);
        } else if (currentState == CircuitState.CLOSED) {
            int failures = consecutiveFailures.incrementAndGet();
            if (failures >= config.getFailureThreshold()) {
                log.warn("Circuit [{}] reached threshold of {} failures. Tripping to OPEN.", key, failures);
                transitionTo(CircuitState.OPEN);
            }
        }
    }

    /**
     * Explicitly reset circuit breaker back to CLOSED.
     */
    public void reset() {
        transitionTo(CircuitState.CLOSED);
        consecutiveFailures.set(0);
        halfOpenTrialCount.set(0);
        halfOpenSuccessCount.set(0);
        log.info("Circuit [{}] manually reset to CLOSED.", key);
    }

    /**
     * Manually trip circuit breaker to OPEN (e.g. for testing or emergency cutoff).
     */
    public void trip() {
        transitionTo(CircuitState.OPEN);
        log.warn("Circuit [{}] manually tripped to OPEN.", key);
    }

    public CircuitBreakerMetricsDto getMetrics() {
        checkOpenStateExpiry();
        Duration remaining = state.get() == CircuitState.OPEN ? getRemainingOpenDuration() : null;
        return CircuitBreakerMetricsDto.builder()
                .key(key)
                .state(state.get())
                .totalCalls(totalCalls.get())
                .successfulCalls(successfulCalls.get())
                .failedCalls(failedCalls.get())
                .rejectedCalls(rejectedCalls.get())
                .consecutiveFailures(consecutiveFailures.get())
                .halfOpenSuccesses(halfOpenSuccessCount.get())
                .lastStateTransition(lastStateTransitionTime)
                .lastFailureTime(lastFailureTime)
                .remainingOpenSeconds(remaining != null ? Math.max(0, remaining.toSeconds()) : null)
                .build();
    }

    private void checkOpenStateExpiry() {
        if (state.get() == CircuitState.OPEN) {
            Instant openExpiry = lastStateTransitionTime.plus(config.getOpenDuration());
            if (Instant.now().isAfter(openExpiry)) {
                // Attempt transition to HALF_OPEN
                if (state.compareAndSet(CircuitState.OPEN, CircuitState.HALF_OPEN)) {
                    lastStateTransitionTime = Instant.now();
                    halfOpenTrialCount.set(0);
                    halfOpenSuccessCount.set(0);
                    log.info("Circuit [{}] OPEN timeout expired. Transitioned to HALF_OPEN.", key);
                }
            }
        }
    }

    private Duration getRemainingOpenDuration() {
        Instant expiry = lastStateTransitionTime.plus(config.getOpenDuration());
        Instant now = Instant.now();
        if (now.isBefore(expiry)) {
            return Duration.between(now, expiry);
        }
        return Duration.ZERO;
    }

    private void transitionTo(CircuitState newState) {
        CircuitState previous = state.getAndSet(newState);
        if (previous != newState) {
            lastStateTransitionTime = Instant.now();
            if (newState == CircuitState.CLOSED) {
                consecutiveFailures.set(0);
                halfOpenTrialCount.set(0);
                halfOpenSuccessCount.set(0);
            }
            log.info("Circuit [{}] transition: {} -> {}", key, previous, newState);
        }
    }
}
