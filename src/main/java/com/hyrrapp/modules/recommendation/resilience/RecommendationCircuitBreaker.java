package com.hyrrapp.modules.recommendation.resilience;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe, low-overhead Circuit Breaker for Recommendation Engine operations (Module 38).
 * Manages states:
 * - CLOSED: Normal healthy operation. Tracks failures.
 * - OPEN: Fast-fails or diverts calls to degraded-mode fallback when consecutive failure threshold is exceeded.
 * - HALF_OPEN: Trial state permitting a bounded number of probe executions to verify dependency recovery.
 */
@Slf4j
@Getter
public class RecommendationCircuitBreaker {

    public enum State {
        CLOSED,
        OPEN,
        HALF_OPEN
    }

    private final String name;
    private final int failureThreshold;
    private final Duration openDuration;
    private final int halfOpenPermits;

    private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
    private final AtomicInteger failureCount = new AtomicInteger(0);
    private final AtomicInteger consecutiveSuccesses = new AtomicInteger(0);
    private final AtomicInteger halfOpenAttempts = new AtomicInteger(0);
    private final AtomicReference<Instant> lastStateChange = new AtomicReference<>(Instant.now());

    public RecommendationCircuitBreaker(String name) {
        this(name, 5, Duration.ofSeconds(30), 3);
    }

    public RecommendationCircuitBreaker(String name, int failureThreshold, Duration openDuration) {
        this(name, failureThreshold, openDuration, 1);
    }

    public RecommendationCircuitBreaker(String name, int failureThreshold, Duration openDuration, int halfOpenPermits) {
        this.name = name;
        this.failureThreshold = Math.max(1, failureThreshold);
        this.openDuration = openDuration != null ? openDuration : Duration.ofSeconds(30);
        this.halfOpenPermits = Math.max(1, halfOpenPermits);
    }

    /**
     * Checks whether execution is permitted through the circuit breaker.
     * Transitions OPEN -> HALF_OPEN when openDuration has elapsed.
     *
     * @return true if execution is permitted, false if circuit is OPEN
     */
    public boolean allowExecution() {
        State currentState = state.get();

        if (currentState == State.CLOSED) {
            return true;
        }

        if (currentState == State.OPEN) {
            Instant openedAt = lastStateChange.get();
            if (Duration.between(openedAt, Instant.now()).compareTo(openDuration) >= 0) {
                if (state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                    lastStateChange.set(Instant.now());
                    halfOpenAttempts.set(0);
                    consecutiveSuccesses.set(0);
                    log.info("CircuitBreaker '{}' transitioning from OPEN to HALF_OPEN (trial mode)", name);
                    return true;
                }
            }
            return false;
        }

        // HALF_OPEN: allow limited permits
        return halfOpenAttempts.incrementAndGet() <= halfOpenPermits;
    }

    /**
     * Records a successful operation execution.
     * In HALF_OPEN, transitions to CLOSED if consecutive successes reach permit threshold.
     */
    public void recordSuccess() {
        State currentState = state.get();
        if (currentState == State.HALF_OPEN) {
            int successes = consecutiveSuccesses.incrementAndGet();
            if (successes >= halfOpenPermits) {
                if (state.compareAndSet(State.HALF_OPEN, State.CLOSED)) {
                    lastStateChange.set(Instant.now());
                    failureCount.set(0);
                    halfOpenAttempts.set(0);
                    consecutiveSuccesses.set(0);
                    log.info("CircuitBreaker '{}' recovered: transitioned from HALF_OPEN to CLOSED (HEALTHY)", name);
                }
            }
        } else if (currentState == State.CLOSED) {
            failureCount.set(0);
        }
    }

    public void recordFailure() {
        recordFailure(null);
    }

    /**
     * Records an operation failure.
     * In CLOSED, trips to OPEN if failure threshold is reached.
     * In HALF_OPEN, immediately re-trips to OPEN.
     */
    public void recordFailure(Throwable throwable) {
        State currentState = state.get();

        if (currentState == State.CLOSED) {
            int currentFailures = failureCount.incrementAndGet();
            if (currentFailures >= failureThreshold) {
                if (state.compareAndSet(State.CLOSED, State.OPEN)) {
                    lastStateChange.set(Instant.now());
                    log.warn("CircuitBreaker '{}' TRIPPED to OPEN after {} consecutive failures. Cause: {}",
                            name, currentFailures, throwable != null ? throwable.getMessage() : "Unknown");
                }
            }
        } else if (currentState == State.HALF_OPEN) {
            if (state.compareAndSet(State.HALF_OPEN, State.OPEN)) {
                lastStateChange.set(Instant.now());
                log.warn("CircuitBreaker '{}' re-tripped to OPEN during trial probe in HALF_OPEN state. Cause: {}",
                        name, throwable != null ? throwable.getMessage() : "Unknown");
            }
        }
    }

    /**
     * Resets the circuit breaker explicitly back to CLOSED state.
     */
    public void reset() {
        state.set(State.CLOSED);
        failureCount.set(0);
        consecutiveSuccesses.set(0);
        halfOpenAttempts.set(0);
        lastStateChange.set(Instant.now());
        log.info("CircuitBreaker '{}' explicitly reset to CLOSED (HEALTHY)", name);
    }

    /**
     * Manually trips the circuit breaker to OPEN state (for administrative/testing purposes).
     */
    public void trip() {
        state.set(State.OPEN);
        lastStateChange.set(Instant.now());
        log.warn("CircuitBreaker '{}' explicitly tripped to OPEN", name);
    }

    public State getState() {
        // Evaluate dynamic transition if openDuration elapsed
        if (state.get() == State.OPEN) {
            Instant openedAt = lastStateChange.get();
            if (Duration.between(openedAt, Instant.now()).compareTo(openDuration) >= 0) {
                if (state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                    lastStateChange.set(Instant.now());
                    halfOpenAttempts.set(0);
                    consecutiveSuccesses.set(0);
                }
            }
        }
        return state.get();
    }

    public int getFailureCount() {
        return failureCount.get();
    }

    public Instant getLastStateChange() {
        return lastStateChange.get();
    }
}
