package com.hyrrapp.common.observability.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enterprise metrics collector for Transactional Outbox and asynchronous domain event delivery (Module 05).
 */
@Slf4j
@Component
public class OutboxObservabilityMetrics {

    public static final String METRIC_OUTBOX_BACKLOG = "hyrrapp.outbox.backlog";
    public static final String METRIC_OUTBOX_OLDEST_AGE = "hyrrapp.outbox.oldest_event_age_seconds";
    public static final String METRIC_OUTBOX_DISPATCHED = "hyrrapp.outbox.dispatched.total";
    public static final String METRIC_OUTBOX_RETRIES = "hyrrapp.outbox.retries.total";
    public static final String METRIC_OUTBOX_QUARANTINE = "hyrrapp.outbox.quarantine.total";

    private final MeterRegistry meterRegistry;
    private final AtomicInteger pendingEventBacklog = new AtomicInteger(0);
    private final AtomicLong oldestPendingEventAgeSeconds = new AtomicLong(0L);

    public OutboxObservabilityMetrics() {
        this(new SimpleMeterRegistry());
    }

    public OutboxObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();

        Gauge.builder(METRIC_OUTBOX_BACKLOG, pendingEventBacklog, AtomicInteger::get)
                .description("Current count of unpublished events pending in the transactional outbox")
                .register(this.meterRegistry);

        Gauge.builder(METRIC_OUTBOX_OLDEST_AGE, oldestPendingEventAgeSeconds, AtomicLong::get)
                .description("Age in seconds of the oldest unpublished event in the transactional outbox")
                .register(this.meterRegistry);
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    public void updateBacklog(int pendingCount, long oldestAgeSeconds) {
        pendingEventBacklog.set(Math.max(0, pendingCount));
        oldestPendingEventAgeSeconds.set(Math.max(0L, oldestAgeSeconds));
    }

    public int getPendingBacklog() {
        return pendingEventBacklog.get();
    }

    public long getOldestAgeSeconds() {
        return oldestPendingEventAgeSeconds.get();
    }

    public void recordDispatch(String eventType, String outcome) {
        try {
            Counter.builder(METRIC_OUTBOX_DISPATCHED)
                    .description("Total outbox events dispatched")
                    .tag("event_type", sanitize(eventType, "unknown"))
                    .tag("outcome", sanitize(outcome, "success"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record outbox dispatch metric: {}", ex.getMessage());
        }
    }

    public void recordRetry(String eventType) {
        try {
            Counter.builder(METRIC_OUTBOX_RETRIES)
                    .description("Total dispatch retry attempts for outbox events")
                    .tag("event_type", sanitize(eventType, "unknown"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record outbox retry metric: {}", ex.getMessage());
        }
    }

    public void recordQuarantine(String eventType, String reason) {
        try {
            Counter.builder(METRIC_OUTBOX_QUARANTINE)
                    .description("Total outbox events dead-lettered to quarantine after max retries")
                    .tag("event_type", sanitize(eventType, "unknown"))
                    .tag("reason", sanitize(reason, "max_retries_exceeded"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record outbox quarantine metric: {}", ex.getMessage());
        }
    }

    private static String sanitize(String input, String fallback) {
        if (input == null || input.isBlank()) return fallback;
        String sanitized = input.trim().toLowerCase().replaceAll("[^a-z0-9_\\-.]", "_");
        return sanitized.length() > 40 ? sanitized.substring(0, 40) : sanitized;
    }
}
