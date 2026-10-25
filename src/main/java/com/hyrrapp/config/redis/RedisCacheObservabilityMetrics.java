package com.hyrrapp.config.redis;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Enterprise Redis Cache Observability Metrics (Module 14).
 * Publishes bounded-cardinality telemetry for cache operations, hit/miss ratios,
 * invalidation outcomes, and stale-write race suppressions into Micrometer.
 *
 * Enforces strict label normalization to prevent unbounded cardinality explosions.
 */
@Slf4j
@Component
public class RedisCacheObservabilityMetrics {

    public static final String METRIC_CACHE_REQUESTS_TOTAL = "hyrrapp.cache.requests.total";
    public static final String METRIC_CACHE_OPERATIONS_DURATION = "hyrrapp.cache.operations.duration";
    public static final String METRIC_CACHE_INVALIDATIONS_TOTAL = "hyrrapp.cache.invalidations.total";
    public static final String METRIC_CACHE_STALE_SUPPRESSED = "hyrrapp.cache.stale.suppressed.total";

    private final MeterRegistry meterRegistry;

    public RedisCacheObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    public void recordRequest(String cacheName, String result) {
        try {
            String safeCache = sanitizeDimension(cacheName, "general");
            String safeResult = sanitizeResult(result);

            Counter.builder(METRIC_CACHE_REQUESTS_TOTAL)
                    .description("Total cache access requests partitioned by cache and outcome")
                    .tag("cache", safeCache)
                    .tag("result", safeResult)
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record cache request metric: {}", ex.getMessage());
        }
    }

    public void recordDuration(String cacheName, String operation, Duration duration) {
        try {
            String safeCache = sanitizeDimension(cacheName, "general");
            String safeOp = sanitizeDimension(operation, "op");

            Timer.builder(METRIC_CACHE_OPERATIONS_DURATION)
                    .description("Latency distribution of Redis cache operations")
                    .tag("cache", safeCache)
                    .tag("operation", safeOp)
                    .register(meterRegistry)
                    .record(duration);
        } catch (Exception ex) {
            log.trace("Failed to record cache operation duration: {}", ex.getMessage());
        }
    }

    public void recordInvalidation(String cacheName, String status) {
        try {
            String safeCache = sanitizeDimension(cacheName, "general");
            String safeStatus = "success".equalsIgnoreCase(status) ? "success" : "failure";

            Counter.builder(METRIC_CACHE_INVALIDATIONS_TOTAL)
                    .description("Total cache invalidation operations")
                    .tag("cache", safeCache)
                    .tag("status", safeStatus)
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record cache invalidation metric: {}", ex.getMessage());
        }
    }

    public void recordStaleWriteSuppressed(String cacheName) {
        try {
            String safeCache = sanitizeDimension(cacheName, "general");

            Counter.builder(METRIC_CACHE_STALE_SUPPRESSED)
                    .description("Total stale write repopulations suppressed by generation or version guard")
                    .tag("cache", safeCache)
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record stale write suppression: {}", ex.getMessage());
        }
    }

    private String sanitizeDimension(String input, String fallback) {
        if (input == null || input.isBlank()) return fallback;
        String sanitized = input.trim().toLowerCase().replaceAll("[^a-z0-9_\\-]", "_");
        if (sanitized.length() > 40) {
            sanitized = sanitized.substring(0, 40);
        }
        return sanitized;
    }

    private String sanitizeResult(String result) {
        if (result == null) return "unknown";
        return switch (result.toLowerCase()) {
            case "hit" -> "hit";
            case "miss" -> "miss";
            case "fallback" -> "fallback";
            case "stale_suppressed" -> "stale_suppressed";
            default -> "other";
        };
    }
}
