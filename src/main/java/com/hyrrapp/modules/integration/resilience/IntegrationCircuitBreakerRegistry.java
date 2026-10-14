package com.hyrrapp.modules.integration.resilience;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Registry and lifecycle manager for all integration circuit breakers.
 * Manages per-provider and per-tenant circuit breaker instances.
 */
@Slf4j
@Component
public class IntegrationCircuitBreakerRegistry {

    private final ConcurrentMap<String, IntegrationCircuitBreaker> circuitBreakers = new ConcurrentHashMap<>();

    private final int defaultFailureThreshold;
    private final Duration defaultOpenDuration;
    private final int defaultHalfOpenPermits;

    public IntegrationCircuitBreakerRegistry(
            @Value("${hyrrapp.integration.circuitbreaker.failure-threshold:5}") int defaultFailureThreshold,
            @Value("${hyrrapp.integration.circuitbreaker.open-duration-seconds:30}") long defaultOpenDurationSeconds,
            @Value("${hyrrapp.integration.circuitbreaker.half-open-permits:3}") int defaultHalfOpenPermits) {
        this.defaultFailureThreshold = defaultFailureThreshold;
        this.defaultOpenDuration = Duration.ofSeconds(defaultOpenDurationSeconds);
        this.defaultHalfOpenPermits = defaultHalfOpenPermits;
    }

    /**
     * Resolves or creates a circuit breaker for the given key.
     */
    public IntegrationCircuitBreaker getOrCreate(String key) {
        return circuitBreakers.computeIfAbsent(key, k -> {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(defaultFailureThreshold)
                    .openDuration(defaultOpenDuration)
                    .halfOpenPermits(defaultHalfOpenPermits)
                    .build();
            log.info("Registered new CircuitBreaker for key '{}'", k);
            return new IntegrationCircuitBreaker(k, config);
        });
    }

    /**
     * Resolves or creates a circuit breaker with custom config.
     */
    public IntegrationCircuitBreaker getOrCreate(String key, CircuitBreakerConfig config) {
        return circuitBreakers.computeIfAbsent(key, k -> new IntegrationCircuitBreaker(k, config));
    }

    /**
     * Retrieves an existing circuit breaker, or null if not found.
     */
    public IntegrationCircuitBreaker get(String key) {
        return circuitBreakers.get(key);
    }

    /**
     * Returns all registered circuit breakers.
     */
    public Collection<IntegrationCircuitBreaker> getAll() {
        return circuitBreakers.values();
    }

    /**
     * Resets a specific circuit breaker.
     */
    public boolean reset(String key) {
        IntegrationCircuitBreaker cb = circuitBreakers.get(key);
        if (cb != null) {
            cb.reset();
            return true;
        }
        return false;
    }

    /**
     * Trips a specific circuit breaker.
     */
    public boolean trip(String key) {
        IntegrationCircuitBreaker cb = circuitBreakers.get(key);
        if (cb != null) {
            cb.trip();
            return true;
        }
        return false;
    }

    /**
     * Resets all registered circuit breakers.
     */
    public void resetAll() {
        circuitBreakers.values().forEach(IntegrationCircuitBreaker::reset);
        log.info("All integration circuit breakers have been reset.");
    }
}
