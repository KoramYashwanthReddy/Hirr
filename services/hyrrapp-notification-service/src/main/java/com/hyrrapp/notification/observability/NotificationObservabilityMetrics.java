package com.hyrrapp.notification.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Module 34: Centralized Observability & Production Metrics Collector.
 * Enforces strict bounded tag cardinality to prevent Prometheus time-series explosion.
 * Zero user IDs, notification IDs, recipient emails, or arbitrary exception messages.
 */
@Slf4j
@Component
public class NotificationObservabilityMetrics {

    // Notification Processing Metrics
    public static final String METRIC_NOTIFICATIONS_ACCEPTED = "hyrrapp.notifications.accepted.total";
    public static final String METRIC_NOTIFICATIONS_PROCESSED = "hyrrapp.notifications.processed.total";
    public static final String METRIC_NOTIFICATIONS_PROCESSING_DURATION = "hyrrapp.notifications.processing.duration";
    public static final String METRIC_NOTIFICATIONS_SUPPRESSED = "hyrrapp.notifications.suppressed.total";
    public static final String METRIC_NOTIFICATIONS_DUPLICATES = "hyrrapp.notifications.duplicates.total";
    public static final String METRIC_NOTIFICATIONS_RETRIED = "hyrrapp.notifications.retried.total";

    // Email Delivery Metrics
    public static final String METRIC_EMAIL_ATTEMPTS = "hyrrapp.email.delivery.attempts.total";
    public static final String METRIC_EMAIL_DURATION = "hyrrapp.email.delivery.duration";
    public static final String METRIC_EMAIL_FAILURES = "hyrrapp.email.delivery.failures.total";

    // Messaging Consumer Metrics
    public static final String METRIC_EVENTS_CONSUMED = "hyrrapp.events.consumed.total";
    public static final String METRIC_EVENTS_DURATION = "hyrrapp.events.processing.duration";
    public static final String METRIC_EVENTS_FAILURES = "hyrrapp.events.failures.total";

    // Workflow & Automation Metrics
    public static final String METRIC_AUTOMATION_EXECUTIONS = "hyrrapp.automation.executions.total";
    public static final String METRIC_AUTOMATION_DURATION = "hyrrapp.automation.execution.duration";

    // Redis Cache & Distributed Lock Metrics (Module 37)
    public static final String METRIC_CACHE_HITS = "hyrrapp.notification.cache.hits.total";
    public static final String METRIC_CACHE_MISSES = "hyrrapp.notification.cache.misses.total";
    public static final String METRIC_CACHE_ERRORS = "hyrrapp.notification.cache.errors.total";
    public static final String METRIC_LOCK_ACQUISITION = "hyrrapp.notification.lock.acquisitions.total";

    private final MeterRegistry meterRegistry;

    public NotificationObservabilityMetrics() {
        this(new SimpleMeterRegistry());
    }

    @Autowired(required = false)
    public NotificationObservabilityMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    /**
     * Records a notification accepted for processing.
     */
    public void recordNotificationAccepted(String type, String channel, String priority) {
        try {
            Counter.builder(METRIC_NOTIFICATIONS_ACCEPTED)
                    .description("Total notifications accepted into processing pipeline")
                    .tag("type", sanitize(type, "UNKNOWN"))
                    .tag("channel", sanitize(channel, "IN_APP"))
                    .tag("priority", sanitize(priority, "NORMAL"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records notification processing outcome and duration.
     */
    public void recordNotificationProcessed(String channel, String outcome, Duration duration) {
        try {
            String safeChannel = sanitize(channel, "IN_APP");
            String safeOutcome = sanitize(outcome, "SUCCESS");

            Counter.builder(METRIC_NOTIFICATIONS_PROCESSED)
                    .description("Total notifications processed through delivery pipeline")
                    .tag("channel", safeChannel)
                    .tag("outcome", safeOutcome)
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_NOTIFICATIONS_PROCESSING_DURATION)
                        .description("End-to-end duration of notification processing")
                        .tag("channel", safeChannel)
                        .tag("outcome", safeOutcome)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records a notification suppressed or rejected by policies/entitlements.
     */
    public void recordNotificationSuppressed(String channel, String reason) {
        try {
            Counter.builder(METRIC_NOTIFICATIONS_SUPPRESSED)
                    .description("Total notifications suppressed or dropped by business policy")
                    .tag("channel", sanitize(channel, "IN_APP"))
                    .tag("reason", sanitize(reason, "POLICY_SUPPRESSED"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records a duplicate notification event detected.
     */
    public void recordDuplicateEvent(String eventType) {
        try {
            Counter.builder(METRIC_NOTIFICATIONS_DUPLICATES)
                    .description("Total duplicate notification events detected and skipped")
                    .tag("event_type", sanitize(eventType, "UNKNOWN_EVENT"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records a notification delivery retry attempt.
     */
    public void recordNotificationRetried(String channel) {
        try {
            Counter.builder(METRIC_NOTIFICATIONS_RETRIED)
                    .description("Total notification delivery retry attempts")
                    .tag("channel", sanitize(channel, "IN_APP"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records email provider delivery attempt and latency.
     */
    public void recordEmailDelivery(String provider, String outcome, Duration duration) {
        try {
            String safeProvider = sanitize(provider, "DEFAULT_PROVIDER");
            String safeOutcome = sanitize(outcome, "SUCCESS");

            Counter.builder(METRIC_EMAIL_ATTEMPTS)
                    .description("Total email provider delivery requests")
                    .tag("provider", safeProvider)
                    .tag("outcome", safeOutcome)
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_EMAIL_DURATION)
                        .description("Duration distribution of email provider delivery requests")
                        .tag("provider", safeProvider)
                        .tag("outcome", safeOutcome)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records email provider failure.
     */
    public void recordEmailFailure(String provider, String errorType) {
        try {
            Counter.builder(METRIC_EMAIL_FAILURES)
                    .description("Total email delivery provider errors")
                    .tag("provider", sanitize(provider, "DEFAULT_PROVIDER"))
                    .tag("error_type", sanitize(errorType, "PROVIDER_ERROR"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records message consumed from broker.
     */
    public void recordEventConsumed(String eventType, String outcome, Duration duration) {
        try {
            String safeEventType = sanitize(eventType, "UNKNOWN_EVENT");
            String safeOutcome = sanitize(outcome, "SUCCESS");

            Counter.builder(METRIC_EVENTS_CONSUMED)
                    .description("Total domain events consumed from message broker")
                    .tag("event_type", safeEventType)
                    .tag("outcome", safeOutcome)
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_EVENTS_DURATION)
                        .description("Duration of message consumer processing")
                        .tag("event_type", safeEventType)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records event consumer processing failure.
     */
    public void recordEventFailure(String eventType, String errorType) {
        try {
            Counter.builder(METRIC_EVENTS_FAILURES)
                    .description("Total event consumer processing failures")
                    .tag("event_type", sanitize(eventType, "UNKNOWN_EVENT"))
                    .tag("error_type", sanitize(errorType, "CONSUMER_ERROR"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    /**
     * Records automation rule execution outcome and duration.
     */
    public void recordAutomationExecution(String triggerType, String outcome, Duration duration) {
        try {
            String safeTrigger = sanitize(triggerType, "DOMAIN_EVENT");
            String safeOutcome = sanitize(outcome, "COMPLETED");

            Counter.builder(METRIC_AUTOMATION_EXECUTIONS)
                    .description("Total notification automation rule executions")
                    .tag("trigger_type", safeTrigger)
                    .tag("outcome", safeOutcome)
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_AUTOMATION_DURATION)
                        .description("Duration of automation rule evaluations")
                        .tag("trigger_type", safeTrigger)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    public void recordCacheHit(String cacheName) {
        try {
            Counter.builder(METRIC_CACHE_HITS)
                    .description("Total notification cache hits")
                    .tag("cache", sanitize(cacheName, "GENERAL"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    public void recordCacheMiss(String cacheName) {
        try {
            Counter.builder(METRIC_CACHE_MISSES)
                    .description("Total notification cache misses")
                    .tag("cache", sanitize(cacheName, "GENERAL"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    public void recordCacheError(String cacheName, String operation) {
        try {
            Counter.builder(METRIC_CACHE_ERRORS)
                    .description("Total notification cache errors")
                    .tag("cache", sanitize(cacheName, "GENERAL"))
                    .tag("operation", sanitize(operation, "UNKNOWN"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    public void recordLockAcquisition(String domain, boolean success) {
        try {
            Counter.builder(METRIC_LOCK_ACQUISITION)
                    .description("Total notification distributed lock acquisitions")
                    .tag("domain", sanitize(domain, "SCHEDULER"))
                    .tag("result", success ? "SUCCESS" : "FAILED")
                    .register(meterRegistry)
                    .increment();
        } catch (Exception e) {
            log.trace("Metric recording error: {}", e.getMessage());
        }
    }

    private String sanitize(String input, String defaultValue) {
        if (input == null || input.isBlank()) {
            return defaultValue;
        }
        return input.trim().toUpperCase().replaceAll("[^A-Z0-9_.-]", "_");
    }
}

