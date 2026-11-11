package com.hyrrapp.common.communication.resilience;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * High-performance, non-blocking, thread-safe circuit breaker for internal HTTP communication (Module 06).
 *
 * Lifecycle:
 * 1. CLOSED: Requests execute normally. Consecutive failures are tracked.
 *    When consecutiveFailures >= failureThreshold -> transitions to OPEN.
 * 2. OPEN: All requests fast-fail with CircuitBreakerOpenException.
 *    After openDuration expires -> transitions to HALF_OPEN.
 * 3. HALF_OPEN: Allows bounded trial probe calls (halfOpenPermits).
 *    - If all probes succeed -> transitions back to CLOSED (recovery).
 *    - If any probe fails -> immediately transitions back to OPEN.
 */
@Slf4j
public class CircuitBreaker {

    private final String targetService;
    private final CircuitBreakerConfig config;

    private final AtomicReference<CircuitState> state = new AtomicReference<>(CircuitState.CLOSED);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicInteger halfOpenTrialCount = new AtomicInteger(0);
    private final AtomicInteger halfOpenSuccessCount = new AtomicInteger(0);

    private final AtomicLong totalCalls = new AtomicLong(0L);
    private final AtomicLong successfulCalls = new AtomicLong(0L);
    private final AtomicLong failedCalls = new AtomicLong(0L);
    private final AtomicLong rejectedCalls = new AtomicLong(0L);

    private volatile Instant lastStateTransitionTime = Instant.now();
    private volatile Instant lastFailureTime = null;

    private final CopyOnWriteArrayList<BiConsumer<CircuitState, CircuitState>> stateTransitionListeners = new CopyOnWriteArrayList<>();

    public CircuitBreaker(String targetService) {
        this(targetService, CircuitBreakerConfig.defaultConfig());
    }

    public CircuitBreaker(String targetService, CircuitBreakerConfig config) {
        this.targetService = targetService != null ? targetService.trim().toLowerCase() : "unknown";
        this.config = config != null ? config : CircuitBreakerConfig.defaultConfig();
    }

    public String getTargetService() {
        return targetService;
    }

    public CircuitBreakerConfig getConfig() {
        return config;
    }

    public CircuitState getState() {
        checkOpenStateExpiry();
        return state.get();
    }

    public void addStateTransitionListener(BiConsumer<CircuitState, CircuitState> listener) {
        if (listener != null) {
            this.stateTransitionListeners.add(listener);
        }
    }

    /**
     * Acquires permission to execute a request. Fast-fails with CircuitBreakerOpenException if OPEN.
     */
    public void acquirePermission() {
        checkOpenStateExpiry();
        CircuitState currentState = state.get();

        if (currentState == CircuitState.OPEN) {
            rejectedCalls.incrementAndGet();
            Duration remaining = getRemainingOpenDuration();
            throw new CircuitBreakerOpenException(targetService, remaining);
        }

        if (currentState == CircuitState.HALF_OPEN) {
            int currentTrials = halfOpenTrialCount.incrementAndGet();
            if (currentTrials > config.getHalfOpenPermits()) {
                rejectedCalls.incrementAndGet();
                throw new CircuitBreakerOpenException(targetService, Duration.ofSeconds(1));
            }
        }

        totalCalls.incrementAndGet();
    }

    /**
     * Records a successful execution.
     */
    public void onSuccess() {
        successfulCalls.incrementAndGet();
        CircuitState currentState = state.get();

        if (currentState == CircuitState.HALF_OPEN) {
            int successes = halfOpenSuccessCount.incrementAndGet();
            if (successes >= config.getHalfOpenPermits()) {
                log.info("Circuit breaker for '{}' recovered: {} trial probes succeeded. Transitioning to CLOSED.",
                        targetService, successes);
                transitionTo(CircuitState.CLOSED);
            }
        } else if (currentState == CircuitState.CLOSED) {
            consecutiveFailures.set(0);
        }
    }

    /**
     * Records a failed execution.
     */
    public void onFailure(Throwable throwable) {
        if (!isCircuitFailure(throwable)) {
            // Client errors (4xx) and rejection exceptions do not count as downstream circuit failures
            return;
        }

        failedCalls.incrementAndGet();
        lastFailureTime = Instant.now();
        CircuitState currentState = state.get();

        if (currentState == CircuitState.HALF_OPEN) {
            log.warn("Circuit breaker for '{}' probe failed with {}. Tripping back to OPEN.",
                    targetService, throwable != null ? throwable.getClass().getSimpleName() : "unknown");
            transitionTo(CircuitState.OPEN);
        } else if (currentState == CircuitState.CLOSED) {
            int failures = consecutiveFailures.incrementAndGet();
            if (failures >= config.getFailureThreshold()) {
                log.warn("Circuit breaker for '{}' exceeded failure threshold ({}/{}). Tripping to OPEN.",
                        targetService, failures, config.getFailureThreshold());
                transitionTo(CircuitState.OPEN);
            }
        }
    }

    public boolean isCircuitFailure(Throwable throwable) {
        if (throwable == null) {
            return false;
        }
        if (throwable instanceof CircuitBreakerOpenException || throwable instanceof BulkheadFullException) {
            return false;
        }
        if (config.getRecordFailurePredicate() != null) {
            return config.getRecordFailurePredicate().test(throwable);
        }
        if (throwable instanceof com.hyrrapp.common.communication.InternalServiceException ise) {
            return ise.getStatusCode() != null && ise.getStatusCode().is5xxServerError();
        }
        return true;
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
     * Executes a supplier with an explicit fallback when circuit is OPEN or fails.
     */
    public <T> T executeWithFallback(Supplier<T> action, Supplier<T> fallback) {
        try {
            return execute(action);
        } catch (CircuitBreakerOpenException ex) {
            log.debug("Circuit breaker OPEN for '{}'. Invoking fallback.", targetService);
            return fallback.get();
        } catch (Throwable t) {
            log.warn("Call to '{}' failed with {}. Invoking fallback.", targetService, t.getMessage());
            return fallback.get();
        }
    }

    /**
     * Resets the circuit breaker back to CLOSED state.
     */
    public void reset() {
        transitionTo(CircuitState.CLOSED);
        consecutiveFailures.set(0);
        halfOpenTrialCount.set(0);
        halfOpenSuccessCount.set(0);
        log.info("Circuit breaker for '{}' manually reset to CLOSED.", targetService);
    }

    public Duration getRemainingOpenDuration() {
        if (state.get() != CircuitState.OPEN) {
            return Duration.ZERO;
        }
        Instant expiration = lastStateTransitionTime.plus(config.getOpenDuration());
        Duration remaining = Duration.between(Instant.now(), expiration);
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }

    private void checkOpenStateExpiry() {
        if (state.get() == CircuitState.OPEN) {
            Instant expiry = lastStateTransitionTime.plus(config.getOpenDuration());
            if (Instant.now().isAfter(expiry)) {
                log.info("Circuit breaker open duration expired for '{}'. Transitioning to HALF_OPEN.", targetService);
                transitionTo(CircuitState.HALF_OPEN);
            }
        }
    }

    private void transitionTo(CircuitState newState) {
        CircuitState oldState = state.getAndSet(newState);
        if (oldState != newState) {
            lastStateTransitionTime = Instant.now();
            if (newState == CircuitState.HALF_OPEN) {
                halfOpenTrialCount.set(0);
                halfOpenSuccessCount.set(0);
            } else if (newState == CircuitState.CLOSED) {
                consecutiveFailures.set(0);
                halfOpenTrialCount.set(0);
                halfOpenSuccessCount.set(0);
            }

            for (BiConsumer<CircuitState, CircuitState> listener : stateTransitionListeners) {
                try {
                    listener.accept(oldState, newState);
                } catch (Exception ex) {
                    log.trace("Error executing circuit transition listener: {}", ex.getMessage());
                }
            }
        }
    }

    public long getTotalCalls() { return totalCalls.get(); }
    public long getSuccessfulCalls() { return successfulCalls.get(); }
    public long getFailedCalls() { return failedCalls.get(); }
    public long getRejectedCalls() { return rejectedCalls.get(); }
    public int getConsecutiveFailures() { return consecutiveFailures.get(); }
}
