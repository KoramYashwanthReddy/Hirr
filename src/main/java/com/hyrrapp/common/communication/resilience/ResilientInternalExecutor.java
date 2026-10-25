package com.hyrrapp.common.communication.resilience;

import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Enterprise orchestrator composing CircuitBreaker, Bulkhead, and RetryPolicy (Module 06).
 */
@Slf4j
@Component
public class ResilientInternalExecutor {

    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final InternalCommunicationMetrics metrics;

    private final ConcurrentHashMap<String, Bulkhead> bulkheads = new ConcurrentHashMap<>();
    private final RetryPolicy defaultRetryPolicy = RetryPolicy.defaultPolicy();

    public ResilientInternalExecutor() {
        this(new CircuitBreakerRegistry(), null);
    }

    @Autowired
    public ResilientInternalExecutor(
            CircuitBreakerRegistry circuitBreakerRegistry,
            @Autowired(required = false) InternalCommunicationMetrics metrics) {
        this.circuitBreakerRegistry = circuitBreakerRegistry != null ? circuitBreakerRegistry : new CircuitBreakerRegistry();
        this.metrics = metrics;
    }

    /**
     * Executes an internal service call under full resilience protection.
     *
     * @param caller calling service name
     * @param targetService target downstream service name
     * @param method HTTP method being invoked
     * @param hasIdempotencyKey whether request carries an idempotency key
     * @param action supplier invoking the HTTP call
     * @return response object
     */
    public <T> T execute(String caller, String targetService, HttpMethod method, boolean hasIdempotencyKey,
                         Supplier<T> action) {
        return execute(caller, targetService, method, hasIdempotencyKey, action, null);
    }

    /**
     * Executes an internal service call under full resilience protection with fallback.
     */
    public <T> T execute(String caller, String targetService, HttpMethod method, boolean hasIdempotencyKey,
                         Supplier<T> action, Supplier<T> fallback) {
        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(targetService);
        Bulkhead bh = bulkheads.computeIfAbsent(targetService.toLowerCase(), Bulkhead::new);

        Supplier<T> protectedCall = () -> {
            cb.acquirePermission();
            try {
                T result = bh.execute(action);
                cb.onSuccess();
                return result;
            } catch (Throwable t) {
                cb.onFailure(t);
                throw t;
            }
        };

        try {
            return defaultRetryPolicy.executeWithRetry(caller, targetService, method, hasIdempotencyKey, protectedCall, metrics);
        } catch (CircuitBreakerOpenException ex) {
            if (metrics != null) {
                metrics.recordCircuitRejection(targetService);
            }
            if (fallback != null) {
                log.info("CircuitBreaker OPEN for '{}'. Invoking fallback for call from '{}'.", targetService, caller);
                return fallback.get();
            }
            throw ex;
        } catch (BulkheadFullException ex) {
            if (metrics != null) {
                metrics.recordBulkheadRejection(caller, targetService);
            }
            if (fallback != null) {
                log.warn("Bulkhead full for '{}'. Invoking fallback for call from '{}'.", targetService, caller);
                return fallback.get();
            }
            throw ex;
        } catch (Throwable t) {
            if (fallback != null) {
                log.warn("Call to '{}' failed with {}. Invoking fallback.", targetService, t.getMessage());
                return fallback.get();
            }
            if (t instanceof RuntimeException re) throw re;
            throw new RuntimeException(t);
        }
    }

    public CircuitBreakerRegistry getCircuitBreakerRegistry() {
        return circuitBreakerRegistry;
    }

    public Bulkhead getBulkhead(String targetService) {
        return bulkheads.computeIfAbsent(targetService.toLowerCase(), Bulkhead::new);
    }
}
