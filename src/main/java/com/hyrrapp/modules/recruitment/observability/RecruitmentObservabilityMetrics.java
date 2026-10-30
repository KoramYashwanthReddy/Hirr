package com.hyrrapp.modules.recruitment.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Enterprise Micrometer metrics collector for HirrApp Recruitment subsystem (Module 43).
 *
 * CRITICAL CARDINALITY SAFEGUARD:
 * Strictly avoids unbounded dimensions (no user IDs, emails, application IDs, candidate names,
 * phone numbers, tenant IDs, or arbitrary free text). Uses only bounded enumeration tags.
 */
@Component
@Slf4j
public class RecruitmentObservabilityMetrics {

    public static final String METRIC_WORKFLOWS_TOTAL = "hyrrapp.recruitment.workflows.total";
    public static final String METRIC_WORKFLOWS_DURATION = "hyrrapp.recruitment.workflows.duration";
    public static final String METRIC_SUBMISSIONS_TOTAL = "hyrrapp.recruitment.application.submissions.total";
    public static final String METRIC_TRANSITIONS_CONFLICTS_TOTAL = "hyrrapp.recruitment.transitions.conflicts.total";
    public static final String METRIC_INTERVIEW_CONFLICTS_TOTAL = "hyrrapp.recruitment.interview.conflicts.total";
    public static final String METRIC_EVALUATIONS_TOTAL = "hyrrapp.recruitment.evaluations.total";
    public static final String METRIC_OFFERS_TOTAL = "hyrrapp.recruitment.offers.total";
    public static final String METRIC_OUTBOX_BACKLOG = "hyrrapp.recruitment.outbox.backlog";
    public static final String METRIC_NOTIFICATIONS_TOTAL = "hyrrapp.recruitment.notifications.total";

    private final MeterRegistry meterRegistry;
    private final AtomicInteger pendingOutboxBacklog = new AtomicInteger(0);

    public RecruitmentObservabilityMetrics() {
        this(new SimpleMeterRegistry());
    }

    public RecruitmentObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();

        Gauge.builder(METRIC_OUTBOX_BACKLOG, pendingOutboxBacklog, AtomicInteger::get)
                .description("Pending recruitment domain events awaiting asynchronous outbox dispatch")
                .tag("subsystem", "recruitment")
                .register(this.meterRegistry);
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    public void updateOutboxBacklog(int count) {
        pendingOutboxBacklog.set(Math.max(0, count));
    }

    public int getPendingOutboxBacklog() {
        return pendingOutboxBacklog.get();
    }

    /**
     * Records recruitment workflow execution latency and completion outcome.
     */
    public void recordWorkflow(String operation, String outcome, String stage, Duration duration) {
        try {
            String safeOp = sanitize(operation, "unknown_operation");
            String safeOutcome = sanitize(outcome, "UNKNOWN");
            String safeStage = sanitize(stage, "GENERAL");

            Counter.builder(METRIC_WORKFLOWS_TOTAL)
                    .description("Total recruitment workflow operations executed")
                    .tag("operation", safeOp)
                    .tag("outcome", safeOutcome)
                    .tag("stage", safeStage)
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_WORKFLOWS_DURATION)
                        .description("Duration distribution of recruitment workflow operations")
                        .tag("operation", safeOp)
                        .tag("outcome", safeOutcome)
                        .tag("stage", safeStage)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception ex) {
            log.trace("Failed to record workflow metric: {}", ex.getMessage());
        }
    }

    /**
     * Records candidate application submission attempt.
     */
    public void recordSubmission(String outcome, Duration duration) {
        try {
            String safeOutcome = sanitize(outcome, "SUCCESS");
            Counter.builder(METRIC_SUBMISSIONS_TOTAL)
                    .description("Total job application submission attempts")
                    .tag("outcome", safeOutcome)
                    .register(meterRegistry)
                    .increment();

            recordWorkflow("application_submission", safeOutcome, "APPLIED", duration);
        } catch (Exception ex) {
            log.trace("Failed to record submission metric: {}", ex.getMessage());
        }
    }

    /**
     * Records stage transition conflicts (optimistic lock failures, invalid transitions).
     */
    public void recordTransitionConflict(String fromStage, String targetStage, String conflictType) {
        try {
            Counter.builder(METRIC_TRANSITIONS_CONFLICTS_TOTAL)
                    .description("Total candidate stage transition conflicts and optimistic locking failures")
                    .tag("from_stage", sanitize(fromStage, "UNKNOWN"))
                    .tag("target_stage", sanitize(targetStage, "UNKNOWN"))
                    .tag("conflict_type", sanitize(conflictType, "LOCK_MISMATCH"))
                    .register(meterRegistry)
                    .increment();

            recordWorkflow("stage_transition", "CONFLICT", targetStage, null);
        } catch (Exception ex) {
            log.trace("Failed to record transition conflict metric: {}", ex.getMessage());
        }
    }

    /**
     * Records interview scheduling outcome or double-booking conflict.
     */
    public void recordInterviewConflict() {
        try {
            Counter.builder(METRIC_INTERVIEW_CONFLICTS_TOTAL)
                    .description("Total interview scheduling conflicts and slot collisions")
                    .tag("conflict_reason", "SLOT_UNAVAILABLE")
                    .register(meterRegistry)
                    .increment();

            recordWorkflow("interview_scheduling", "CONFLICT", "INTERVIEW", null);
        } catch (Exception ex) {
            log.trace("Failed to record interview conflict metric: {}", ex.getMessage());
        }
    }

    /**
     * Records scorecard evaluation submission.
     */
    public void recordEvaluation(String stage, String recommendation, String outcome) {
        try {
            Counter.builder(METRIC_EVALUATIONS_TOTAL)
                    .description("Total candidate scorecard evaluations recorded")
                    .tag("stage", sanitize(stage, "TECHNICAL"))
                    .tag("recommendation", sanitize(recommendation, "HIRE"))
                    .tag("outcome", sanitize(outcome, "SUCCESS"))
                    .register(meterRegistry)
                    .increment();

            recordWorkflow("candidate_evaluation", outcome, stage, null);
        } catch (Exception ex) {
            log.trace("Failed to record evaluation metric: {}", ex.getMessage());
        }
    }

    /**
     * Records job offer lifecycle actions (create, approve, accept, decline, expire).
     */
    public void recordOfferOperation(String operation, String outcome, Duration duration) {
        try {
            Counter.builder(METRIC_OFFERS_TOTAL)
                    .description("Total offer lifecycle operations executed")
                    .tag("operation", sanitize(operation, "offer_create"))
                    .tag("outcome", sanitize(outcome, "SUCCESS"))
                    .register(meterRegistry)
                    .increment();

            recordWorkflow(operation, outcome, "OFFER", duration);
        } catch (Exception ex) {
            log.trace("Failed to record offer metric: {}", ex.getMessage());
        }
    }

    /**
     * Records recruitment notification dispatch outcome.
     */
    public void recordNotification(String notificationType, String outcome) {
        try {
            Counter.builder(METRIC_NOTIFICATIONS_TOTAL)
                    .description("Total recruitment notifications processed")
                    .tag("type", sanitize(notificationType, "EMAIL"))
                    .tag("outcome", sanitize(outcome, "DISPATCHED"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record notification metric: {}", ex.getMessage());
        }
    }

    private String sanitize(String value, String defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value.trim().toLowerCase().replaceAll("[^a-z0-9_.-]", "_");
    }
}

