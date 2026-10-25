package com.hyrrapp.common.observability.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Enterprise metrics collector for synchronous internal service-to-service communication (Module 05).
 * Enforces strict bounded label cardinality to prevent Prometheus time-series explosion.
 */
@Slf4j
@Component
public class InternalCommunicationMetrics {

    public static final String METRIC_INTERNAL_REQUESTS_TOTAL = "hyrrapp.internal.requests.total";
    public static final String METRIC_INTERNAL_REQUEST_DURATION = "hyrrapp.internal.requests.duration";
    public static final String METRIC_INTERNAL_TIMEOUTS = "hyrrapp.internal.requests.timeouts";
    public static final String METRIC_INTERNAL_FAILURES = "hyrrapp.internal.requests.failures";
    public static final String METRIC_INTERNAL_RETRIES = "hyrrapp.internal.requests.retries";
    public static final String METRIC_CIRCUIT_BREAKER_TRANSITIONS = "hyrrapp.resilience.circuit_breaker.transitions";
    public static final String METRIC_CIRCUIT_BREAKER_REJECTIONS = "hyrrapp.resilience.circuit_breaker.rejections";
    public static final String METRIC_BULKHEAD_REJECTIONS = "hyrrapp.resilience.bulkhead.rejections";
    public static final String METRIC_DISCOVERY_RESOLUTION_FAILURES = "hyrrapp.discovery.resolution.failures";

    private final MeterRegistry meterRegistry;

    public InternalCommunicationMetrics() {
        this(new SimpleMeterRegistry());
    }

    public InternalCommunicationMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    /**
     * Records an internal HTTP call outcome with low-cardinality tags.
     */
    public void recordRequest(String caller, String targetService, int statusCode, Duration duration) {
        try {
            String safeCaller = sanitizeTag(caller, "unknown");
            String safeTarget = sanitizeTag(targetService, "unknown");
            String statusClass = getStatusClass(statusCode);
            String outcome = getOutcome(statusCode);

            Counter.builder(METRIC_INTERNAL_REQUESTS_TOTAL)
                    .description("Total internal HTTP service requests")
                    .tag("caller", safeCaller)
                    .tag("target_service", safeTarget)
                    .tag("status_class", statusClass)
                    .tag("outcome", outcome)
                    .register(meterRegistry)
                    .increment();

            Timer.builder(METRIC_INTERNAL_REQUEST_DURATION)
                    .description("Duration distribution of internal HTTP requests")
                    .tag("caller", safeCaller)
                    .tag("target_service", safeTarget)
                    .tag("status_class", statusClass)
                    .tag("outcome", outcome)
                    .register(meterRegistry)
                    .record(duration);
        } catch (Exception ex) {
            log.trace("Failed to record internal communication request metric: {}", ex.getMessage());
        }
    }

    public void recordTimeout(String caller, String targetService) {
        try {
            Counter.builder(METRIC_INTERNAL_TIMEOUTS)
                    .description("Total internal HTTP request timeouts")
                    .tag("caller", sanitizeTag(caller, "unknown"))
                    .tag("target_service", sanitizeTag(targetService, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record internal timeout metric: {}", ex.getMessage());
        }
    }

    public void recordFailure(String caller, String targetService, String failureType) {
        try {
            Counter.builder(METRIC_INTERNAL_FAILURES)
                    .description("Total internal HTTP request connectivity failures")
                    .tag("caller", sanitizeTag(caller, "unknown"))
                    .tag("target_service", sanitizeTag(targetService, "unknown"))
                    .tag("failure_type", sanitizeTag(failureType, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record internal failure metric: {}", ex.getMessage());
        }
    }

    public void recordRetry(String caller, String targetService) {
        try {
            Counter.builder(METRIC_INTERNAL_RETRIES)
                    .description("Total retries executed for internal HTTP requests")
                    .tag("caller", sanitizeTag(caller, "unknown"))
                    .tag("target_service", sanitizeTag(targetService, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record internal retry metric: {}", ex.getMessage());
        }
    }

    public void recordCircuitTransition(String targetService, String fromState, String toState) {
        try {
            Counter.builder(METRIC_CIRCUIT_BREAKER_TRANSITIONS)
                    .description("Total circuit breaker state transitions")
                    .tag("target_service", sanitizeTag(targetService, "unknown"))
                    .tag("from_state", sanitizeTag(fromState, "unknown"))
                    .tag("to_state", sanitizeTag(toState, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record circuit transition metric: {}", ex.getMessage());
        }
    }

    public void recordCircuitRejection(String targetService) {
        try {
            Counter.builder(METRIC_CIRCUIT_BREAKER_REJECTIONS)
                    .description("Total internal calls rejected by open circuit breaker")
                    .tag("target_service", sanitizeTag(targetService, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record circuit rejection metric: {}", ex.getMessage());
        }
    }

    public void recordBulkheadRejection(String caller, String targetService) {
        try {
            Counter.builder(METRIC_BULKHEAD_REJECTIONS)
                    .description("Total internal calls rejected by saturated bulkhead")
                    .tag("caller", sanitizeTag(caller, "unknown"))
                    .tag("target_service", sanitizeTag(targetService, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record bulkhead rejection metric: {}", ex.getMessage());
        }
    }

    public void recordResolutionFailure(String targetService) {
        try {
            Counter.builder(METRIC_DISCOVERY_RESOLUTION_FAILURES)
                    .description("Total service discovery resolution failures")
                    .tag("target_service", sanitizeTag(targetService, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record resolution failure metric: {}", ex.getMessage());
        }
    }

    public static String getStatusClass(int statusCode) {
        if (statusCode >= 200 && statusCode < 300) return "2xx";
        if (statusCode >= 300 && statusCode < 400) return "3xx";
        if (statusCode >= 400 && statusCode < 500) return "4xx";
        if (statusCode >= 500 && statusCode < 600) return "5xx";
        return "other";
    }

    public static String getOutcome(int statusCode) {
        if (statusCode >= 200 && statusCode < 400) return "SUCCESS";
        if (statusCode >= 400 && statusCode < 500) return "CLIENT_ERROR";
        if (statusCode >= 500) return "SERVER_ERROR";
        return "UNKNOWN";
    }

    private static String sanitizeTag(String input, String fallback) {
        if (input == null || input.isBlank()) return fallback;
        String sanitized = input.trim().toLowerCase().replaceAll("[^a-z0-9_\\-.]", "_");
        return sanitized.length() > 40 ? sanitized.substring(0, 40) : sanitized;
    }
}
