package com.hyrrapp.modules.recommendation.resilience;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

/**
 * Enterprise Resilience Service for Recommendation Subsystem (Module 38).
 * Provides managed circuit breakers, safe degraded-mode execution fallbacks,
 * and failure containment without impacting client availability.
 */
@Service
@Slf4j
public class RecommendationResilienceService {

    private final ConcurrentMap<String, RecommendationCircuitBreaker> circuitBreakers = new ConcurrentHashMap<>();

    private final int defaultFailureThreshold;
    private final Duration defaultOpenDuration;
    private final int defaultHalfOpenPermits;

    public RecommendationResilienceService(
            @Value("${hyrrapp.recommendation.resilience.failure-threshold:5}") int defaultFailureThreshold,
            @Value("${hyrrapp.recommendation.resilience.open-duration-seconds:30}") long defaultOpenDurationSeconds,
            @Value("${hyrrapp.recommendation.resilience.half-open-permits:3}") int defaultHalfOpenPermits) {
        this.defaultFailureThreshold = defaultFailureThreshold;
        this.defaultOpenDuration = Duration.ofSeconds(defaultOpenDurationSeconds);
        this.defaultHalfOpenPermits = defaultHalfOpenPermits;
    }

    /**
     * Resolves or registers a named CircuitBreaker.
     *
     * @param circuitKey unique identifier for the circuit (e.g., "jobs_matching", "redis_cache")
     * @return RecommendationCircuitBreaker instance
     */
    public RecommendationCircuitBreaker getOrCreate(String circuitKey) {
        return circuitBreakers.computeIfAbsent(circuitKey, key ->
                new RecommendationCircuitBreaker(key, defaultFailureThreshold, defaultOpenDuration, defaultHalfOpenPermits));
    }

    /**
     * Executes the given primary supplier under circuit breaker protection.
     * If the circuit is OPEN or the primary action fails, safely invokes the provided fallback.
     *
     * @param circuitKey      circuit breaker identifier
     * @param primaryAction   standard recommendation computation action
     * @param fallbackAction  degraded-mode fallback supplier (e.g., returning cached/default items)
     * @param <T>             return type
     * @return result of primaryAction or fallbackAction
     */
    public <T> T executeWithFallback(String circuitKey, Supplier<T> primaryAction, Supplier<T> fallbackAction) {
        RecommendationCircuitBreaker cb = getOrCreate(circuitKey);

        if (!cb.allowExecution()) {
            log.warn("CircuitBreaker '{}' is OPEN. Fast-failing to degraded-mode fallback.", circuitKey);
            return fallbackAction != null ? fallbackAction.get() : null;
        }

        try {
            T result = primaryAction.get();
            cb.recordSuccess();
            return result;
        } catch (Throwable ex) {
            cb.recordFailure(ex);
            log.warn("Primary execution failed under CircuitBreaker '{}': {}. Engaging degraded-mode fallback.",
                    circuitKey, ex.getMessage());

            if (fallbackAction != null) {
                try {
                    return fallbackAction.get();
                } catch (Throwable fallbackEx) {
                    log.error("Degraded-mode fallback also failed under CircuitBreaker '{}': {}",
                            circuitKey, fallbackEx.getMessage());
                    throw fallbackEx instanceof RuntimeException
                            ? (RuntimeException) fallbackEx
                            : new RuntimeException("Fallback failed: " + fallbackEx.getMessage(), fallbackEx);
                }
            }
            throw ex instanceof RuntimeException
                    ? (RuntimeException) ex
                    : new RuntimeException("Primary execution failed and no fallback provided: " + ex.getMessage(), ex);
        }
    }

    public Collection<RecommendationCircuitBreaker> getAllCircuitBreakers() {
        return Collections.unmodifiableCollection(circuitBreakers.values());
    }

    public RecommendationCircuitBreaker getCircuitBreaker(String circuitKey) {
        return getOrCreate(circuitKey);
    }

    public void resetAll() {
        circuitBreakers.values().forEach(RecommendationCircuitBreaker::reset);
    }

    public void resetAllCircuitBreakers() {
        resetAll();
    }
}
