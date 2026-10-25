package com.hyrrapp.common.observability.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Enterprise Redis and Distributed Cache Observability Metrics (Module 24).
 * Enforces strict low-cardinality tags and safe fail-open recording.
 */
@Component
@Slf4j
public class RedisObservabilityMetrics {

    public static final String METRIC_REDIS_OPERATIONS_TOTAL = "hyrrapp.redis.operations.total";
    public static final String METRIC_REDIS_OPERATIONS_DURATION = "hyrrapp.redis.operations.duration";
    public static final String METRIC_REDIS_OPERATIONS_FAILURES = "hyrrapp.redis.operations.failures";
    public static final String METRIC_REDIS_CACHE_HITS = "hyrrapp.redis.cache.hits";
    public static final String METRIC_REDIS_CACHE_MISSES = "hyrrapp.redis.cache.misses";
    public static final String METRIC_REDIS_FALLBACK_MEMORY = "hyrrapp.redis.fallback.memory.total";

    private final MeterRegistry meterRegistry;

    public RedisObservabilityMetrics() {
        this(new SimpleMeterRegistry());
    }

    public RedisObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    public void recordOperation(String operation, String status, Duration duration) {
        try {
            String safeOp = sanitize(operation, "unknown");
            String safeStatus = sanitize(status, "success");

            Counter.builder(METRIC_REDIS_OPERATIONS_TOTAL)
                    .description("Total count of Redis operations executed")
                    .tag("operation", safeOp)
                    .tag("status", safeStatus)
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_REDIS_OPERATIONS_DURATION)
                        .description("Latency distribution of Redis operations")
                        .tag("operation", safeOp)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception ex) {
            log.trace("Failed to record Redis operation metric: {}", ex.getMessage());
        }
    }

    public void recordFailure(String operation, String errorType) {
        try {
            Counter.builder(METRIC_REDIS_OPERATIONS_FAILURES)
                    .description("Total count of Redis operation failures")
                    .tag("operation", sanitize(operation, "unknown"))
                    .tag("error_type", sanitize(errorType, "connection_error"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record Redis failure metric: {}", ex.getMessage());
        }
    }

    public void recordHit(String cacheName) {
        try {
            Counter.builder(METRIC_REDIS_CACHE_HITS)
                    .description("Total cache hit count")
                    .tag("cache", sanitize(cacheName, "default"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record cache hit metric: {}", ex.getMessage());
        }
    }

    public void recordMiss(String cacheName) {
        try {
            Counter.builder(METRIC_REDIS_CACHE_MISSES)
                    .description("Total cache miss count")
                    .tag("cache", sanitize(cacheName, "default"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record cache miss metric: {}", ex.getMessage());
        }
    }

    public void recordMemoryFallback(String operation) {
        try {
            Counter.builder(METRIC_REDIS_FALLBACK_MEMORY)
                    .description("Count of operations degraded to in-memory fallback due to Redis unavailability")
                    .tag("operation", sanitize(operation, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record memory fallback metric: {}", ex.getMessage());
        }
    }

    private static String sanitize(String input, String fallback) {
        if (input == null || input.isBlank()) return fallback;
        String sanitized = input.trim().toLowerCase().replaceAll("[^a-z0-9_\\-.]", "_");
        return sanitized.length() > 40 ? sanitized.substring(0, 40) : sanitized;
    }
}
