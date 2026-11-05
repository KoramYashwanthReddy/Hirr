package com.hyrrapp.search.reliability;

import com.hyrrapp.search.observability.SearchOperationMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe circuit breaker implementation for HUSP search dependencies (Module 48).
 * Supports state transitions between CLOSED, OPEN, and HALF_OPEN, protects against
 * cascading service degradation, and prevents client validation/authorization errors
 * from erroneously tripping dependency health status.
 */
@Slf4j
public class SearchCircuitBreaker {

    private final String name;
    private final SearchResilienceProperties.CircuitBreakerProperties properties;
    private final SearchFailureClassifier failureClassifier;
    private final ObjectProvider<SearchOperationMetrics> metricsProvider;

    private final AtomicReference<CircuitBreakerState> state = new AtomicReference<>(CircuitBreakerState.CLOSED);
    private final AtomicLong lastStateTransitionEpochMs = new AtomicLong(System.currentTimeMillis());

    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicInteger totalCallsInWindow = new AtomicInteger(0);
    private final AtomicInteger failureCallsInWindow = new AtomicInteger(0);

    private final AtomicInteger halfOpenCalls = new AtomicInteger(0);
    private final AtomicInteger halfOpenSuccesses = new AtomicInteger(0);

    public SearchCircuitBreaker(
            String name,
            SearchResilienceProperties.CircuitBreakerProperties properties,
            SearchFailureClassifier failureClassifier,
            ObjectProvider<SearchOperationMetrics> metricsProvider) {
        this.name = name != null ? name : "search-dependency";
        this.properties = properties != null ? properties : new SearchResilienceProperties.CircuitBreakerProperties();
        this.failureClassifier = failureClassifier != null ? failureClassifier : new SearchFailureClassifier();
        this.metricsProvider = metricsProvider;
    }

    public SearchCircuitBreaker(
            String name,
            SearchResilienceProperties.CircuitBreakerProperties properties,
            SearchFailureClassifier failureClassifier) {
        this(name, properties, failureClassifier, null);
    }

    public String getName() {
        return name;
    }

    public CircuitBreakerState getState() {
        // Automatically check if OPEN state has expired and should transition to HALF_OPEN
        if (state.get() == CircuitBreakerState.OPEN) {
            checkAndTransitionToHalfOpen();
        }
        return state.get();
    }

    /**
     * Determines whether an incoming execution call is permitted under current circuit state.
     */
    public boolean allowExecution() {
        if (!properties.isEnabled()) {
            return true;
        }

        CircuitBreakerState current = state.get();
        if (current == CircuitBreakerState.CLOSED) {
            return true;
        }

        if (current == CircuitBreakerState.OPEN) {
            if (checkAndTransitionToHalfOpen()) {
                // Allowed probe call in HALF_OPEN
                return halfOpenCalls.incrementAndGet() <= properties.getHalfOpenPermittedCalls();
            }
            return false;
        }

        if (current == CircuitBreakerState.HALF_OPEN) {
            return halfOpenCalls.incrementAndGet() <= properties.getHalfOpenPermittedCalls();
        }

        return false;
    }

    /**
     * Records a successful execution. If in HALF_OPEN, advances towards closing the circuit.
     */
    public void recordSuccess() {
        if (!properties.isEnabled()) {
            return;
        }

        consecutiveFailures.set(0);

        if (state.get() == CircuitBreakerState.HALF_OPEN) {
            int successes = halfOpenSuccesses.incrementAndGet();
            if (successes >= properties.getHalfOpenPermittedCalls()) {
                transitionTo(CircuitBreakerState.CLOSED, "Probing succeeded with " + successes + " successful calls");
                resetCounters();
            }
        }
    }

    /**
     * Records an execution failure. Client validation and authorization rejections are ignored.
     */
    public void recordFailure(Throwable ex) {
        if (!properties.isEnabled()) {
            return;
        }

        if (ex != null && failureClassifier.isPermanent(ex)) {
            // Client errors (400, 403, etc.) must NEVER degrade the dependency circuit
            log.debug("CircuitBreaker[{}] ignoring permanent client error: {}", name, ex.getClass().getSimpleName());
            return;
        }

        CircuitBreakerState current = state.get();
        if (current == CircuitBreakerState.HALF_OPEN) {
            transitionTo(CircuitBreakerState.OPEN, "Probing call failed in HALF_OPEN state");
            return;
        }

        if (current == CircuitBreakerState.CLOSED) {
            int consec = consecutiveFailures.incrementAndGet();
            int total = totalCallsInWindow.incrementAndGet();
            int failures = failureCallsInWindow.incrementAndGet();

            boolean tripConsecutive = consec >= properties.getConsecutiveFailureThreshold();
            boolean tripRate = total >= properties.getMinimumCalls()
                    && (((double) failures / total) * 100.0 >= properties.getFailureRateThresholdPercentage());

            if (tripConsecutive || tripRate) {
                String reason = tripConsecutive
                        ? "Consecutive failure threshold reached: " + consec
                        : "Failure rate threshold reached: " + failures + "/" + total;
                transitionTo(CircuitBreakerState.OPEN, reason);
            }
        }
    }

    /**
     * Resets the circuit breaker to closed state with clean statistics.
     */
    public void reset() {
        state.set(CircuitBreakerState.CLOSED);
        lastStateTransitionEpochMs.set(System.currentTimeMillis());
        resetCounters();
        log.info("CircuitBreaker[{}] reset to CLOSED state", name);
    }

    private boolean checkAndTransitionToHalfOpen() {
        long elapsedSinceOpen = System.currentTimeMillis() - lastStateTransitionEpochMs.get();
        if (elapsedSinceOpen >= properties.getResetTimeoutMs()) {
            if (state.compareAndSet(CircuitBreakerState.OPEN, CircuitBreakerState.HALF_OPEN)) {
                lastStateTransitionEpochMs.set(System.currentTimeMillis());
                halfOpenCalls.set(0);
                halfOpenSuccesses.set(0);
                log.info("CircuitBreaker[{}] transitioned from OPEN to HALF_OPEN after {}ms cool-down",
                        name, elapsedSinceOpen);
                recordTransitionMetric("OPEN", "HALF_OPEN");
                return true;
            }
        }
        return state.get() == CircuitBreakerState.HALF_OPEN;
    }

    private void transitionTo(CircuitBreakerState newState, String reason) {
        CircuitBreakerState oldState = state.getAndSet(newState);
        if (oldState != newState) {
            lastStateTransitionEpochMs.set(System.currentTimeMillis());
            log.warn("CircuitBreaker[{}] state changed: {} -> {} (reason: {})", name, oldState, newState, reason);
            recordTransitionMetric(oldState.name(), newState.name());
        }
    }

    private void resetCounters() {
        consecutiveFailures.set(0);
        totalCallsInWindow.set(0);
        failureCallsInWindow.set(0);
        halfOpenCalls.set(0);
        halfOpenSuccesses.set(0);
    }

    private void recordTransitionMetric(String from, String to) {
        if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
            try {
                metricsProvider.getIfAvailable().recordCircuitBreakerTransition(name, from, to);
            } catch (Exception ex) {
                log.debug("Metric recording suppressed error: {}", ex.getMessage());
            }
        }
    }
}

