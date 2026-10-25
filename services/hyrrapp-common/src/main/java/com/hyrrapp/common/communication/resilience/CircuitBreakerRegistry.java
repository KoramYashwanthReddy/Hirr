package com.hyrrapp.common.communication.resilience;

import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe registry managing per-service CircuitBreaker instances across the application (Module 06).
 */
@Slf4j
@Component
public class CircuitBreakerRegistry {

    private final ConcurrentHashMap<String, CircuitBreaker> circuitBreakers = new ConcurrentHashMap<>();
    private final InternalCommunicationMetrics metrics;

    public CircuitBreakerRegistry() {
        this(null);
    }

    @Autowired
    public CircuitBreakerRegistry(@Autowired(required = false) InternalCommunicationMetrics metrics) {
        this.metrics = metrics;
    }

    /**
     * Gets or creates a CircuitBreaker for the specified target service using default configuration.
     */
    public CircuitBreaker getOrCreate(String targetService) {
        return getOrCreate(targetService, CircuitBreakerConfig.defaultConfig());
    }

    /**
     * Gets or creates a CircuitBreaker with specific configuration.
     */
    public CircuitBreaker getOrCreate(String targetService, CircuitBreakerConfig config) {
        String key = targetService != null ? targetService.trim().toLowerCase() : "unknown";
        return circuitBreakers.computeIfAbsent(key, k -> {
            CircuitBreaker cb = new CircuitBreaker(k, config);
            if (metrics != null) {
                cb.addStateTransitionListener((oldState, newState) -> {
                    metrics.recordCircuitTransition(k, oldState.name(), newState.name());
                });
            }
            log.info("Initialized CircuitBreaker for internal service '{}' (failureThreshold={}, openDuration={}s)",
                    k, config.getFailureThreshold(), config.getOpenDuration().toSeconds());
            return cb;
        });
    }

    public Map<String, CircuitBreaker> getAll() {
        return Map.copyOf(circuitBreakers);
    }

    public void resetAll() {
        circuitBreakers.values().forEach(CircuitBreaker::reset);
    }
}
