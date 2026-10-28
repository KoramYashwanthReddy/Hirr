package com.hyrrapp.modules.jobs.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Enterprise Jobs Domain Observability Metrics Collector (Module 35).
 * Enforces strict low-cardinality dimensions to prevent metric series explosion.
 */
@Component
@Slf4j
public class JobObservabilityMetrics {

    public static final String METRIC_JOBS_CREATIONS_TOTAL = "hyrrapp.jobs.creations.total";
    public static final String METRIC_JOBS_TRANSITIONS_TOTAL = "hyrrapp.jobs.lifecycle.transitions.total";
    public static final String METRIC_JOBS_QUOTA_REJECTIONS_TOTAL = "hyrrapp.jobs.quota.rejections.total";
    public static final String METRIC_JOBS_QUOTA_CONSUMED_TOTAL = "hyrrapp.jobs.quota.consumed.total";
    public static final String METRIC_JOBS_VALIDATION_ERRORS_TOTAL = "hyrrapp.jobs.validation.errors.total";
    public static final String METRIC_JOBS_SCHEDULER_EXECUTIONS_TOTAL = "hyrrapp.jobs.scheduler.executions.total";
    public static final String METRIC_JOBS_SCHEDULER_DURATION = "hyrrapp.jobs.scheduler.duration";

    private final MeterRegistry meterRegistry;

    public JobObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    /**
     * Records job creation attempts with bounded dimensions.
     */
    public void recordJobCreation(boolean isCompany, boolean isDraft, boolean success) {
        try {
            Counter.builder(METRIC_JOBS_CREATIONS_TOTAL)
                    .description("Total count of job requisition creation attempts")
                    .tag("type", isCompany ? "COMPANY" : "INDIVIDUAL")
                    .tag("status", isDraft ? "DRAFT" : "PUBLISHED")
                    .tag("outcome", success ? "SUCCESS" : "FAILURE")
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.debug("Failed to record job creation metric: {}", ex.getMessage());
        }
    }

    /**
     * Records job lifecycle state transitions with bounded dimensions.
     */
    public void recordJobLifecycleTransition(String fromStatus, String toStatus, boolean success) {
        try {
            Counter.builder(METRIC_JOBS_TRANSITIONS_TOTAL)
                    .description("Total count of job lifecycle transitions")
                    .tag("from_status", fromStatus != null ? fromStatus.toUpperCase() : "NONE")
                    .tag("to_status", toStatus != null ? toStatus.toUpperCase() : "UNKNOWN")
                    .tag("outcome", success ? "SUCCESS" : "FAILURE")
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.debug("Failed to record job transition metric: {}", ex.getMessage());
        }
    }

    /**
     * Records quota rejections with bounded plan tier and reason tags.
     */
    public void recordQuotaRejection(String tier, String reason) {
        try {
            Counter.builder(METRIC_JOBS_QUOTA_REJECTIONS_TOTAL)
                    .description("Total count of job posting rejections due to subscription quotas")
                    .tag("tier", tier != null ? tier.toUpperCase() : "UNKNOWN")
                    .tag("reason", reason != null ? reason.toUpperCase() : "LIMIT_EXCEEDED")
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.debug("Failed to record quota rejection metric: {}", ex.getMessage());
        }
    }

    /**
     * Records successful quota consumption.
     */
    public void recordQuotaConsumed(String tier) {
        try {
            Counter.builder(METRIC_JOBS_QUOTA_CONSUMED_TOTAL)
                    .description("Total count of consumed job posting quota credits")
                    .tag("tier", tier != null ? tier.toUpperCase() : "STANDARD")
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.debug("Failed to record quota consumed metric: {}", ex.getMessage());
        }
    }

    /**
     * Records validation errors during job drafting or publication.
     */
    public void recordValidationError(String field, String errorType) {
        try {
            Counter.builder(METRIC_JOBS_VALIDATION_ERRORS_TOTAL)
                    .description("Total count of job payload validation errors")
                    .tag("field", field != null ? field.toLowerCase() : "general")
                    .tag("error_type", errorType != null ? errorType.toUpperCase() : "INVALID_VALUE")
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.debug("Failed to record validation error metric: {}", ex.getMessage());
        }
    }

    /**
     * Records execution outcome and duration of background lifecycle scheduler jobs.
     */
    public void recordSchedulerExecution(String task, Duration duration, boolean success) {
        try {
            String safeTask = task != null ? task.toLowerCase() : "unknown";
            Counter.builder(METRIC_JOBS_SCHEDULER_EXECUTIONS_TOTAL)
                    .description("Total executions of jobs background scheduler tasks")
                    .tag("task", safeTask)
                    .tag("outcome", success ? "SUCCESS" : "FAILURE")
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_JOBS_SCHEDULER_DURATION)
                        .description("Duration distribution of jobs background scheduler tasks")
                        .tag("task", safeTask)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception ex) {
            log.debug("Failed to record scheduler metric: {}", ex.getMessage());
        }
    }
}
