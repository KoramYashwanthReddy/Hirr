package com.hyrrapp.common.event;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Micrometer Observability Metrics for Asynchronous Event Messaging (Module 15).
 * Enforces strict label normalization to prevent metric cardinality explosion.
 */
@Slf4j
@Component
public class EventObservabilityMetrics {

    public static final String METRIC_EVENT_PUBLISHED = "hyrrapp.event.published.total";
    public static final String METRIC_EVENT_CONSUMED = "hyrrapp.event.consumed.total";
    public static final String METRIC_EVENT_DURATION = "hyrrapp.event.duration";
    public static final String METRIC_EVENT_QUARANTINE = "hyrrapp.event.quarantine.total";
    public static final String METRIC_EVENT_DUPLICATE = "hyrrapp.event.duplicate.total";

    private final MeterRegistry meterRegistry;

    public EventObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    public void recordPublish(String eventType, String producer, String outcome) {
        try {
            Counter.builder(METRIC_EVENT_PUBLISHED)
                    .description("Total domain and integration events published")
                    .tag("event_type", sanitize(eventType, "unknown"))
                    .tag("producer", sanitize(producer, "hyrrapp"))
                    .tag("outcome", sanitize(outcome, "success"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record event publish metric: {}", ex.getMessage());
        }
    }

    public void recordConsume(String eventType, String consumer, String status) {
        try {
            Counter.builder(METRIC_EVENT_CONSUMED)
                    .description("Total events processed by consumers")
                    .tag("event_type", sanitize(eventType, "unknown"))
                    .tag("consumer", sanitize(consumer, "generic"))
                    .tag("status", sanitize(status, "success"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record event consume metric: {}", ex.getMessage());
        }
    }

    public void recordDuration(String eventType, String consumer, Duration duration) {
        try {
            Timer.builder(METRIC_EVENT_DURATION)
                    .description("Execution latency distribution for event consumer handlers")
                    .tag("event_type", sanitize(eventType, "unknown"))
                    .tag("consumer", sanitize(consumer, "generic"))
                    .register(meterRegistry)
                    .record(duration);
        } catch (Exception ex) {
            log.trace("Failed to record event duration metric: {}", ex.getMessage());
        }
    }

    public void recordQuarantine(String eventType, String reason) {
        try {
            Counter.builder(METRIC_EVENT_QUARANTINE)
                    .description("Total dead-lettered/quarantined events")
                    .tag("event_type", sanitize(eventType, "unknown"))
                    .tag("reason", sanitize(reason, "failure"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record event quarantine metric: {}", ex.getMessage());
        }
    }

    public void recordDuplicate(String eventType, String consumer) {
        try {
            Counter.builder(METRIC_EVENT_DUPLICATE)
                    .description("Total duplicate events suppressed by idempotency guard")
                    .tag("event_type", sanitize(eventType, "unknown"))
                    .tag("consumer", sanitize(consumer, "generic"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record duplicate event metric: {}", ex.getMessage());
        }
    }

    private String sanitize(String input, String fallback) {
        if (input == null || input.isBlank()) return fallback;
        String sanitized = input.trim().toLowerCase().replaceAll("[^a-z0-9_\\-.]", "_");
        if (sanitized.length() > 45) {
            sanitized = sanitized.substring(0, 45);
        }
        return sanitized;
    }
}
