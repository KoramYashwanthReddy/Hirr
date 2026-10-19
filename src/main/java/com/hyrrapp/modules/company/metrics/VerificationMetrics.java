package com.hyrrapp.modules.company.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Production Micrometer Metrics Provider for Company Verification (Module 29).
 * Strictly guarantees low tag cardinality: no user IDs, company IDs, email addresses,
 * document paths, or arbitrary exception messages.
 */
@Slf4j
@Component
public class VerificationMetrics {

    public static final String METRIC_CASES_SUBMITTED = "hyrrapp.verification.cases.submitted";
    public static final String METRIC_CASES_APPROVED = "hyrrapp.verification.cases.approved";
    public static final String METRIC_CASES_REJECTED = "hyrrapp.verification.cases.rejected";
    public static final String METRIC_CASES_CORRECTIONS = "hyrrapp.verification.cases.corrections";
    public static final String METRIC_CASES_RESUBMITTED = "hyrrapp.verification.cases.resubmitted";
    public static final String METRIC_CASES_TRANSITIONS = "hyrrapp.verification.cases.transitions";
    public static final String METRIC_SLA_BREACHES = "hyrrapp.verification.sla.breaches";

    public static final String METRIC_JOBS_ENQUEUED = "hyrrapp.verification.jobs.enqueued";
    public static final String METRIC_JOBS_PROCESSED = "hyrrapp.verification.jobs.processed";
    public static final String METRIC_JOBS_DURATION = "hyrrapp.verification.jobs.duration";
    public static final String METRIC_JOBS_QUEUE_DEPTH = "hyrrapp.verification.jobs.queue_depth";
    public static final String METRIC_JOBS_DEAD_LETTER = "hyrrapp.verification.jobs.dead_letter";
    public static final String METRIC_JOBS_OLDEST_PENDING = "hyrrapp.verification.jobs.oldest_pending_seconds";

    public static final String METRIC_SYNC_EVENTS = "hyrrapp.verification.sync.events";
    public static final String METRIC_BULK_OPERATIONS = "hyrrapp.verification.bulk.operations";
    public static final String METRIC_BULK_ITEMS = "hyrrapp.verification.bulk.items";
    public static final String METRIC_EXPORTS_GENERATED = "hyrrapp.verification.exports.generated";
    public static final String METRIC_EXPORTS_DURATION = "hyrrapp.verification.exports.duration";

    // Allowed Tag Value Sets to enforce strict bounded cardinality
    private static final Set<String> ALLOWED_OUTCOMES = Set.of("SUCCESS", "FAILURE", "RETRY", "DEAD_LETTER", "UNKNOWN");
    private static final Set<String> ALLOWED_ACTIONS = Set.of("APPROVE", "REJECT", "ASSIGN", "HOLD", "UNKNOWN");
    private static final Set<String> ALLOWED_FORMATS = Set.of("CSV", "JSON", "PDF", "UNKNOWN");
    private static final Set<String> ALLOWED_STAGES = Set.of(
            "INITIAL_SUBMISSION", "DOCUMENT_VALIDATION", "IDENTITY_VERIFICATION",
            "COMPLIANCE_CHECK", "REVIEWER_EVALUATION", "FINAL_DECISION", "UNKNOWN"
    );

    private final MeterRegistry registry;

    private final Counter submittedCounter;
    private final Counter approvedCounter;
    private final Counter rejectedCounter;
    private final Counter correctionsCounter;
    private final Counter resubmittedCounter;

    private final Map<String, Counter> parameterizedCounters = new ConcurrentHashMap<>();
    private final Map<String, Timer> parameterizedTimers = new ConcurrentHashMap<>();

    public VerificationMetrics(MeterRegistry registry) {
        this.registry = registry;

        this.submittedCounter = Counter.builder(METRIC_CASES_SUBMITTED)
                .description("Total verification cases submitted")
                .register(registry);

        this.approvedCounter = Counter.builder(METRIC_CASES_APPROVED)
                .description("Total verification cases approved")
                .register(registry);

        this.rejectedCounter = Counter.builder(METRIC_CASES_REJECTED)
                .description("Total verification cases rejected")
                .register(registry);

        this.correctionsCounter = Counter.builder(METRIC_CASES_CORRECTIONS)
                .description("Total verification cases returned for correction")
                .register(registry);

        this.resubmittedCounter = Counter.builder(METRIC_CASES_RESUBMITTED)
                .description("Total verification cases resubmitted")
                .register(registry);
    }

    public void recordCaseSubmitted() {
        submittedCounter.increment();
    }

    public void recordCaseApproved() {
        approvedCounter.increment();
    }

    public void recordCaseRejected() {
        rejectedCounter.increment();
    }

    public void recordCaseCorrections() {
        correctionsCounter.increment();
    }

    public void recordCaseResubmitted() {
        resubmittedCounter.increment();
    }

    public void recordCaseTransition(String fromStatus, String toStatus, String outcome) {
        String safeFrom = sanitizeStatus(fromStatus);
        String safeTo = sanitizeStatus(toStatus);
        String safeOutcome = sanitizeValue(outcome, ALLOWED_OUTCOMES);

        String key = String.format("%s:%s:%s", safeFrom, safeTo, safeOutcome);
        parameterizedCounters.computeIfAbsent(key, k ->
                Counter.builder(METRIC_CASES_TRANSITIONS)
                        .description("Verification case state transitions")
                        .tag("from_status", safeFrom)
                        .tag("to_status", safeTo)
                        .tag("outcome", safeOutcome)
                        .register(registry)
        ).increment();
    }

    public void recordSlaBreach(String stage) {
        String safeStage = sanitizeValue(stage, ALLOWED_STAGES);
        String key = "sla:" + safeStage;
        parameterizedCounters.computeIfAbsent(key, k ->
                Counter.builder(METRIC_SLA_BREACHES)
                        .description("Total verification SLA breaches")
                        .tag("stage", safeStage)
                        .register(registry)
        ).increment();
    }

    public void recordJobEnqueued(String jobType) {
        String safeType = sanitizeJobType(jobType);
        String key = "job_enq:" + safeType;
        parameterizedCounters.computeIfAbsent(key, k ->
                Counter.builder(METRIC_JOBS_ENQUEUED)
                        .description("Verification background jobs enqueued")
                        .tag("job_type", safeType)
                        .register(registry)
        ).increment();
    }

    public void recordJobExecution(String jobType, String outcome, long durationMs) {
        String safeType = sanitizeJobType(jobType);
        String safeOutcome = sanitizeValue(outcome, ALLOWED_OUTCOMES);

        String counterKey = String.format("job_proc:%s:%s", safeType, safeOutcome);
        parameterizedCounters.computeIfAbsent(counterKey, k ->
                Counter.builder(METRIC_JOBS_PROCESSED)
                        .description("Verification background jobs processed")
                        .tag("job_type", safeType)
                        .tag("outcome", safeOutcome)
                        .register(registry)
        ).increment();

        String timerKey = String.format("job_timer:%s:%s", safeType, safeOutcome);
        parameterizedTimers.computeIfAbsent(timerKey, k ->
                Timer.builder(METRIC_JOBS_DURATION)
                        .description("Verification background job execution latency")
                        .tag("job_type", safeType)
                        .tag("outcome", safeOutcome)
                        .publishPercentileHistogram(false)
                        .register(registry)
        ).record(Math.max(0, durationMs), TimeUnit.MILLISECONDS);
    }

    public void recordSyncEvent(String outcome, boolean driftDetected) {
        String safeOutcome = sanitizeValue(outcome, ALLOWED_OUTCOMES);
        String driftTag = driftDetected ? "true" : "false";
        String key = String.format("sync:%s:%s", safeOutcome, driftTag);

        parameterizedCounters.computeIfAbsent(key, k ->
                Counter.builder(METRIC_SYNC_EVENTS)
                        .description("Verification status synchronization events")
                        .tag("outcome", safeOutcome)
                        .tag("drift_detected", driftTag)
                        .register(registry)
        ).increment();
    }

    public void recordBulkOperation(String action, String outcome, long durationMs) {
        String safeAction = sanitizeValue(action, ALLOWED_ACTIONS);
        String safeOutcome = sanitizeValue(outcome, ALLOWED_OUTCOMES);

        String counterKey = String.format("bulk_op:%s:%s", safeAction, safeOutcome);
        parameterizedCounters.computeIfAbsent(counterKey, k ->
                Counter.builder(METRIC_BULK_OPERATIONS)
                        .description("Verification bulk operations executed")
                        .tag("action", safeAction)
                        .tag("outcome", safeOutcome)
                        .register(registry)
        ).increment();
    }

    public void recordBulkItems(String action, String itemStatus, int count) {
        if (count <= 0) return;
        String safeAction = sanitizeValue(action, ALLOWED_ACTIONS);
        String safeStatus = sanitizeValue(itemStatus, ALLOWED_OUTCOMES);

        String key = String.format("bulk_items:%s:%s", safeAction, safeStatus);
        parameterizedCounters.computeIfAbsent(key, k ->
                Counter.builder(METRIC_BULK_ITEMS)
                        .description("Verification bulk items processed")
                        .tag("action", safeAction)
                        .tag("status", safeStatus)
                        .register(registry)
        ).increment(count);
    }

    public void recordExportGenerated(String format, String outcome, long durationMs) {
        String safeFormat = sanitizeValue(format, ALLOWED_FORMATS);
        String safeOutcome = sanitizeValue(outcome, ALLOWED_OUTCOMES);

        String counterKey = String.format("export:%s:%s", safeFormat, safeOutcome);
        parameterizedCounters.computeIfAbsent(counterKey, k ->
                Counter.builder(METRIC_EXPORTS_GENERATED)
                        .description("Verification reports exported")
                        .tag("format", safeFormat)
                        .tag("outcome", safeOutcome)
                        .register(registry)
        ).increment();

        String timerKey = String.format("export_time:%s", safeFormat);
        parameterizedTimers.computeIfAbsent(timerKey, k ->
                Timer.builder(METRIC_EXPORTS_DURATION)
                        .description("Verification report export duration")
                        .tag("format", safeFormat)
                        .register(registry)
        ).record(Math.max(0, durationMs), TimeUnit.MILLISECONDS);
    }

    public void registerJobQueueGauges(
            Supplier<Number> queuedCountSupplier,
            Supplier<Number> deadLetterCountSupplier,
            Supplier<Number> oldestPendingAgeSupplier) {

        Gauge.builder(METRIC_JOBS_QUEUE_DEPTH, queuedCountSupplier)
                .description("Current number of queued verification background jobs")
                .register(registry);

        Gauge.builder(METRIC_JOBS_DEAD_LETTER, deadLetterCountSupplier)
                .description("Current number of dead-lettered verification background jobs")
                .register(registry);

        Gauge.builder(METRIC_JOBS_OLDEST_PENDING, oldestPendingAgeSupplier)
                .description("Age in seconds of the oldest pending verification background job")
                .baseUnit("seconds")
                .register(registry);
    }

    public Map<String, Object> getSnapshot() {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("submittedCases", (long) submittedCounter.count());
        snapshot.put("approvedCases", (long) approvedCounter.count());
        snapshot.put("rejectedCases", (long) rejectedCounter.count());
        snapshot.put("correctionsRequested", (long) correctionsCounter.count());
        snapshot.put("resubmittedCases", (long) resubmittedCounter.count());

        Map<String, Double> dynamicCounters = new LinkedHashMap<>();
        parameterizedCounters.forEach((k, v) -> dynamicCounters.put(k, v.count()));
        snapshot.put("detailedCounters", dynamicCounters);

        return snapshot;
    }

    public MeterRegistry getRegistry() {
        return registry;
    }

    // --- Safety Sanitization Methods ---

    private String sanitizeValue(String raw, Set<String> allowed) {
        if (raw == null) return "UNKNOWN";
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return allowed.contains(normalized) ? normalized : "UNKNOWN";
    }

    private String sanitizeStatus(String raw) {
        if (raw == null) return "UNKNOWN";
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        // Only alphanumeric and underscore, capped at 30 chars
        return normalized.matches("^[A-Z0-9_]{1,30}$") ? normalized : "UNKNOWN";
    }

    private String sanitizeJobType(String raw) {
        if (raw == null) return "UNKNOWN";
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return normalized.matches("^[A-Z0-9_]{1,40}$") ? normalized : "UNKNOWN";
    }
}
