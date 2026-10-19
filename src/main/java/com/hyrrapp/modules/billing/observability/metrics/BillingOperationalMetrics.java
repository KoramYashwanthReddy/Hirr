package com.hyrrapp.modules.billing.observability.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Production Micrometer Metrics Provider for Subscription, Billing, and Payment Operations (Module 59).
 * Strictly guarantees low tag cardinality: no user IDs, customer emails, tenant IDs, subscription IDs,
 * payment identifiers, or unparsed arbitrary error messages in metric tags.
 */
@Slf4j
@Component
public class BillingOperationalMetrics {

    // Metric Names
    public static final String METRIC_PAYMENT_ATTEMPTS = "hirr.billing.payment.attempts.total";
    public static final String METRIC_PAYMENT_SUCCESSES = "hirr.billing.payment.successes.total";
    public static final String METRIC_PAYMENT_FAILURES = "hirr.billing.payment.failures.total";
    public static final String METRIC_PAYMENT_VERIFICATION_FAILURES = "hirr.billing.payment.verification_failures.total";
    public static final String METRIC_PAYMENT_UNKNOWN_OUTCOMES = "hirr.billing.payment.unknown_outcomes.total";
    public static final String METRIC_PAYMENT_DURATION = "hirr.billing.payment.duration";

    public static final String METRIC_WEBHOOK_RECEIVED = "hirr.billing.webhook.received.total";
    public static final String METRIC_WEBHOOK_PROCESSED = "hirr.billing.webhook.processed.total";
    public static final String METRIC_WEBHOOK_FAILURES = "hirr.billing.webhook.processing_failures.total";
    public static final String METRIC_WEBHOOK_SIGNATURE_FAILURES = "hirr.billing.webhook.signature_failures.total";
    public static final String METRIC_WEBHOOK_DUPLICATES = "hirr.billing.webhook.duplicates.total";
    public static final String METRIC_WEBHOOK_RETRIES = "hirr.billing.webhook.retries.total";
    public static final String METRIC_WEBHOOK_DURATION = "hirr.billing.webhook.duration";

    public static final String METRIC_SUB_ACTIVATIONS = "hirr.billing.subscription.activations.total";
    public static final String METRIC_SUB_ACTIVATION_FAILURES = "hirr.billing.subscription.activation_failures.total";
    public static final String METRIC_SUB_RENEWALS = "hirr.billing.subscription.renewals.total";
    public static final String METRIC_SUB_CANCELLATIONS = "hirr.billing.subscription.cancellations.total";
    public static final String METRIC_SUB_EXPIRATIONS = "hirr.billing.subscription.expirations.total";
    public static final String METRIC_PRORATION_DURATION = "hirr.billing.proration.duration";

    public static final String METRIC_REFUND_ATTEMPTS = "hirr.billing.refund.attempts.total";
    public static final String METRIC_REFUND_SUCCESSES = "hirr.billing.refund.successes.total";
    public static final String METRIC_REFUND_FAILURES = "hirr.billing.refund.failures.total";

    public static final String METRIC_INVOICE_GENERATED = "hirr.billing.invoice.generated.total";
    public static final String METRIC_INVOICE_DELIVERY_FAILURES = "hirr.billing.invoice.delivery_failures.total";

    public static final String METRIC_QUOTA_EVALUATIONS = "hirr.billing.quota.evaluations.total";
    public static final String METRIC_ENTITLEMENT_DURATION = "hirr.billing.entitlement.duration";

    // Allowed bounded dimensions (enforcing low cardinality)
    private static final Set<String> ALLOWED_PROVIDERS = Set.of("RAZORPAY", "STRIPE", "MANUAL", "UNKNOWN");
    private static final Set<String> ALLOWED_OPERATION_TYPES = Set.of(
            "NEW_SUBSCRIPTION", "RENEWAL", "PLAN_CHANGE", "TRIAL_CONVERSION", "ADDON_PURCHASE", "UNKNOWN"
    );
    private static final Set<String> ALLOWED_FAILURE_CATEGORIES = Set.of(
            "CARD_DECLINED", "EXPIRED_CARD", "INSUFFICIENT_FUNDS", "TIMEOUT", "NETWORK_ERROR",
            "SIGNATURE_INVALID", "AMOUNT_MISMATCH", "CURRENCY_MISMATCH", "DUPLICATE",
            "CROSS_TENANT_VIOLATION", "AUTHENTICATION_FAILED", "BUSINESS_RULE_REJECTED", "SYSTEM_ERROR", "UNKNOWN"
    );
    private static final Set<String> ALLOWED_SUBSCRIBER_TYPES = Set.of("COMPANY", "INDIVIDUAL_USER", "UNKNOWN");
    private static final Set<String> ALLOWED_RENEWAL_STATUSES = Set.of("COMPLETED", "FAILED", "OUTCOME_UNKNOWN", "RETRY_SCHEDULED", "UNKNOWN");
    private static final Set<String> ALLOWED_QUOTA_DECISIONS = Set.of("ALLOWED", "BLOCKED_LIMIT_EXCEEDED", "BLOCKED_UNAUTHORIZED", "UNKNOWN");

    private final MeterRegistry registry;

    // Direct Pre-registered Micrometer Metrics
    private final Counter paymentAttemptsCounter;
    private final Counter paymentSuccessesCounter;
    private final Counter paymentFailuresCounter;
    private final Counter paymentVerificationFailuresCounter;
    private final Counter paymentUnknownOutcomesCounter;
    private final Timer paymentTimer;

    private final Counter webhookReceivedCounter;
    private final Counter webhookProcessedCounter;
    private final Counter webhookFailuresCounter;
    private final Counter webhookSignatureFailuresCounter;
    private final Counter webhookDuplicatesCounter;
    private final Counter webhookRetriesCounter;
    private final Timer webhookTimer;

    private final Counter subActivationsCounter;
    private final Counter subActivationFailuresCounter;
    private final Counter subRenewalsCounter;
    private final Counter subCancellationsCounter;
    private final Counter subExpirationsCounter;
    private final Timer prorationTimer;

    private final Counter refundAttemptsCounter;
    private final Counter refundSuccessesCounter;
    private final Counter refundFailuresCounter;
    private final Counter invoiceGeneratedCounter;
    private final Counter invoiceDeliveryFailuresCounter;
    private final Counter quotaEvaluationsCounter;
    private final Timer entitlementTimer;

    // Gauges
    private final AtomicInteger circuitBreakerGauge = new AtomicInteger(0); // 0 = CLOSED/HEALTHY, 1 = OPEN/DEGRADED
    private final AtomicInteger redisFallbackGauge = new AtomicInteger(0);  // 0 = NORMAL, 1 = FALLBACK
    private final AtomicLong pendingWebhooksGauge = new AtomicLong(0);
    private final AtomicLong overdueRenewalsGauge = new AtomicLong(0);
    private final AtomicLong deadLetterGauge = new AtomicLong(0);

    // Tagged Counters Map for bounded combinations
    private final Map<String, Counter> taggedCounters = new ConcurrentHashMap<>();

    // In-memory telemetry aggregators for real-time dashboard snapshot
    private final Map<String, AtomicLong> paymentsByProvider = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> failuresByCategory = new ConcurrentHashMap<>();

    public BillingOperationalMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.registry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();

        this.paymentAttemptsCounter = Counter.builder(METRIC_PAYMENT_ATTEMPTS)
                .description("Total commercial payment attempts")
                .register(this.registry);
        this.paymentSuccessesCounter = Counter.builder(METRIC_PAYMENT_SUCCESSES)
                .description("Total confirmed successful payments")
                .register(this.registry);
        this.paymentFailuresCounter = Counter.builder(METRIC_PAYMENT_FAILURES)
                .description("Total failed payment attempts")
                .register(this.registry);
        this.paymentVerificationFailuresCounter = Counter.builder(METRIC_PAYMENT_VERIFICATION_FAILURES)
                .description("Total cryptographic payment verification failures")
                .register(this.registry);
        this.paymentUnknownOutcomesCounter = Counter.builder(METRIC_PAYMENT_UNKNOWN_OUTCOMES)
                .description("Total payment operations resulting in unknown/timeout outcomes")
                .register(this.registry);
        this.paymentTimer = Timer.builder(METRIC_PAYMENT_DURATION)
                .description("Latency of payment gateway communications")
                .register(this.registry);

        this.webhookReceivedCounter = Counter.builder(METRIC_WEBHOOK_RECEIVED)
                .description("Total incoming billing webhooks received")
                .register(this.registry);
        this.webhookProcessedCounter = Counter.builder(METRIC_WEBHOOK_PROCESSED)
                .description("Total billing webhooks successfully processed")
                .register(this.registry);
        this.webhookFailuresCounter = Counter.builder(METRIC_WEBHOOK_FAILURES)
                .description("Total billing webhook processing failures")
                .register(this.registry);
        this.webhookSignatureFailuresCounter = Counter.builder(METRIC_WEBHOOK_SIGNATURE_FAILURES)
                .description("Total billing webhook signature authentication rejections")
                .register(this.registry);
        this.webhookDuplicatesCounter = Counter.builder(METRIC_WEBHOOK_DUPLICATES)
                .description("Total duplicate billing webhooks deduplicated")
                .register(this.registry);
        this.webhookRetriesCounter = Counter.builder(METRIC_WEBHOOK_RETRIES)
                .description("Total webhook processing retry attempts")
                .register(this.registry);
        this.webhookTimer = Timer.builder(METRIC_WEBHOOK_DURATION)
                .description("Latency of webhook ingestion and synchronous event processing")
                .register(this.registry);

        this.subActivationsCounter = Counter.builder(METRIC_SUB_ACTIVATIONS)
                .description("Total successful subscription activations")
                .register(this.registry);
        this.subActivationFailuresCounter = Counter.builder(METRIC_SUB_ACTIVATION_FAILURES)
                .description("Total subscription activation guard failures")
                .register(this.registry);
        this.subRenewalsCounter = Counter.builder(METRIC_SUB_RENEWALS)
                .description("Total subscription renewal operations")
                .register(this.registry);
        this.subCancellationsCounter = Counter.builder(METRIC_SUB_CANCELLATIONS)
                .description("Total subscription cancellation requests")
                .register(this.registry);
        this.subExpirationsCounter = Counter.builder(METRIC_SUB_EXPIRATIONS)
                .description("Total natural or unpaid subscription expirations")
                .register(this.registry);
        this.prorationTimer = Timer.builder(METRIC_PRORATION_DURATION)
                .description("Latency of subscription proration and schedule calculation")
                .register(this.registry);

        this.refundAttemptsCounter = Counter.builder(METRIC_REFUND_ATTEMPTS)
                .description("Total refund requests initiated")
                .register(this.registry);
        this.refundSuccessesCounter = Counter.builder(METRIC_REFUND_SUCCESSES)
                .description("Total refunds confirmed by provider")
                .register(this.registry);
        this.refundFailuresCounter = Counter.builder(METRIC_REFUND_FAILURES)
                .description("Total refund requests failed or rejected")
                .register(this.registry);

        this.invoiceGeneratedCounter = Counter.builder(METRIC_INVOICE_GENERATED)
                .description("Total financial invoices successfully generated")
                .register(this.registry);
        this.invoiceDeliveryFailuresCounter = Counter.builder(METRIC_INVOICE_DELIVERY_FAILURES)
                .description("Total invoice email or document delivery failures")
                .register(this.registry);

        this.quotaEvaluationsCounter = Counter.builder(METRIC_QUOTA_EVALUATIONS)
                .description("Total tenant quota evaluations executed")
                .register(this.registry);
        this.entitlementTimer = Timer.builder(METRIC_ENTITLEMENT_DURATION)
                .description("Latency of entitlement resolution and feature capability checks")
                .register(this.registry);

        // Register Gauges
        this.registry.gauge("hirr.billing.circuit_breaker.state", this.circuitBreakerGauge);
        this.registry.gauge("hirr.billing.redis.fallback_active", this.redisFallbackGauge);
        this.registry.gauge("hirr.billing.webhook.pending.count", this.pendingWebhooksGauge);
        this.registry.gauge("hirr.billing.renewal.overdue.count", this.overdueRenewalsGauge);
        this.registry.gauge("hirr.billing.jobs.dead_letter.count", this.deadLetterGauge);
    }

    public MeterRegistry getRegistry() {
        return this.registry;
    }

    // =========================================================================
    // Payment Instrumentation
    // =========================================================================

    public void recordPaymentAttempt(String provider, String operationType) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        String safeOp = sanitize(operationType, ALLOWED_OPERATION_TYPES);

        paymentAttemptsCounter.increment();
        getOrCreateTaggedCounter(METRIC_PAYMENT_ATTEMPTS, "provider", safeProvider, "operation_type", safeOp).increment();
        paymentsByProvider.computeIfAbsent(safeProvider, k -> new AtomicLong(0)).incrementAndGet();
    }

    public void recordPaymentSuccess(String provider, String operationType, Duration duration) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        String safeOp = sanitize(operationType, ALLOWED_OPERATION_TYPES);

        paymentSuccessesCounter.increment();
        getOrCreateTaggedCounter(METRIC_PAYMENT_SUCCESSES, "provider", safeProvider, "operation_type", safeOp).increment();
        if (duration != null && !duration.isNegative()) {
            paymentTimer.record(duration);
        }
    }

    public void recordPaymentFailure(String provider, String failureCategory) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        String safeCat = sanitize(failureCategory, ALLOWED_FAILURE_CATEGORIES);

        paymentFailuresCounter.increment();
        getOrCreateTaggedCounter(METRIC_PAYMENT_FAILURES, "provider", safeProvider, "failure_category", safeCat).increment();
        failuresByCategory.computeIfAbsent(safeCat, k -> new AtomicLong(0)).incrementAndGet();
    }

    public void recordPaymentVerificationFailure(String provider, String reason) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        String safeReason = sanitize(reason, ALLOWED_FAILURE_CATEGORIES);

        paymentVerificationFailuresCounter.increment();
        getOrCreateTaggedCounter(METRIC_PAYMENT_VERIFICATION_FAILURES, "provider", safeProvider, "reason", safeReason).increment();
        failuresByCategory.computeIfAbsent("SIGNATURE_INVALID", k -> new AtomicLong(0)).incrementAndGet();
    }

    public void recordPaymentUnknownOutcome(String provider) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        paymentUnknownOutcomesCounter.increment();
        getOrCreateTaggedCounter(METRIC_PAYMENT_UNKNOWN_OUTCOMES, "provider", safeProvider, "outcome", "TIMEOUT").increment();
        failuresByCategory.computeIfAbsent("TIMEOUT", k -> new AtomicLong(0)).incrementAndGet();
    }

    // =========================================================================
    // Webhook Instrumentation
    // =========================================================================

    public void recordWebhookReceived(String provider, String eventType) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        webhookReceivedCounter.increment();
        getOrCreateTaggedCounter(METRIC_WEBHOOK_RECEIVED, "provider", safeProvider, "event_type", sanitizeEventType(eventType)).increment();
    }

    public void recordWebhookProcessed(String provider, String eventType, Duration duration) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        webhookProcessedCounter.increment();
        getOrCreateTaggedCounter(METRIC_WEBHOOK_PROCESSED, "provider", safeProvider, "event_type", sanitizeEventType(eventType)).increment();
        if (duration != null && !duration.isNegative()) {
            webhookTimer.record(duration);
        }
    }

    public void recordWebhookFailure(String provider, String failureCategory) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        String safeCat = sanitize(failureCategory, ALLOWED_FAILURE_CATEGORIES);
        webhookFailuresCounter.increment();
        getOrCreateTaggedCounter(METRIC_WEBHOOK_FAILURES, "provider", safeProvider, "failure_category", safeCat).increment();
        failuresByCategory.computeIfAbsent(safeCat, k -> new AtomicLong(0)).incrementAndGet();
    }

    public void recordWebhookSignatureFailure(String provider) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        webhookSignatureFailuresCounter.increment();
        getOrCreateTaggedCounter(METRIC_WEBHOOK_SIGNATURE_FAILURES, "provider", safeProvider, "category", "SIGNATURE_INVALID").increment();
        failuresByCategory.computeIfAbsent("SIGNATURE_INVALID", k -> new AtomicLong(0)).incrementAndGet();
    }

    public void recordWebhookDuplicate(String provider) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        webhookDuplicatesCounter.increment();
        getOrCreateTaggedCounter(METRIC_WEBHOOK_DUPLICATES, "provider", safeProvider, "action", "DEDUPLICATED").increment();
    }

    public void recordWebhookRetry(String provider) {
        String safeProvider = sanitize(provider, ALLOWED_PROVIDERS);
        webhookRetriesCounter.increment();
        getOrCreateTaggedCounter(METRIC_WEBHOOK_RETRIES, "provider", safeProvider, "action", "RETRY").increment();
    }

    // =========================================================================
    // Subscription Lifecycle Instrumentation
    // =========================================================================

    public void recordSubscriptionActivation(String subscriberType) {
        String safeType = sanitize(subscriberType, ALLOWED_SUBSCRIBER_TYPES);
        subActivationsCounter.increment();
        getOrCreateTaggedCounter(METRIC_SUB_ACTIVATIONS, "subscriber_type", safeType, "outcome", "SUCCESS").increment();
    }

    public void recordSubscriptionActivationFailure(String reason) {
        String safeReason = sanitize(reason, ALLOWED_FAILURE_CATEGORIES);
        subActivationFailuresCounter.increment();
        getOrCreateTaggedCounter(METRIC_SUB_ACTIVATION_FAILURES, "reason", safeReason, "outcome", "BLOCKED").increment();
    }

    public void recordSubscriptionRenewal(String status) {
        String safeStatus = sanitize(status, ALLOWED_RENEWAL_STATUSES);
        subRenewalsCounter.increment();
        getOrCreateTaggedCounter(METRIC_SUB_RENEWALS, "status", safeStatus, "operation", "RENEWAL").increment();
    }

    public void recordSubscriptionCancellation(String timing) {
        subCancellationsCounter.increment();
        getOrCreateTaggedCounter(METRIC_SUB_CANCELLATIONS, "timing", sanitize(timing, Set.of("IMMEDIATE", "END_OF_PERIOD", "UNKNOWN")), "action", "CANCEL").increment();
    }

    public void recordSubscriptionExpiration(String reason) {
        subExpirationsCounter.increment();
        getOrCreateTaggedCounter(METRIC_SUB_EXPIRATIONS, "reason", sanitize(reason, Set.of("NATURAL", "NON_PAYMENT", "TRIAL_EXPIRED", "UNKNOWN")), "action", "EXPIRE").increment();
    }

    public void recordProrationDuration(Duration duration) {
        if (duration != null && !duration.isNegative()) {
            prorationTimer.record(duration);
        }
    }

    // =========================================================================
    // Refunds, Invoices & Quotas Instrumentation
    // =========================================================================

    public void recordRefundAttempt() {
        refundAttemptsCounter.increment();
    }

    public void recordRefundSuccess() {
        refundSuccessesCounter.increment();
    }

    public void recordRefundFailure(String failureCategory) {
        refundFailuresCounter.increment();
        failuresByCategory.computeIfAbsent(sanitize(failureCategory, ALLOWED_FAILURE_CATEGORIES), k -> new AtomicLong(0)).incrementAndGet();
    }

    public void recordInvoiceGenerated() {
        invoiceGeneratedCounter.increment();
    }

    public void recordInvoiceDeliveryFailure() {
        invoiceDeliveryFailuresCounter.increment();
    }

    public void recordQuotaEvaluation(String metricKey, String decision) {
        quotaEvaluationsCounter.increment();
        getOrCreateTaggedCounter(METRIC_QUOTA_EVALUATIONS,
                "metric_key", sanitize(metricKey, Set.of("ACTIVE_JOB_POSTINGS", "TEAM_SEATS", "CANDIDATE_SEARCH", "STORAGE_GB", "UNKNOWN")),
                "decision", sanitize(decision, ALLOWED_QUOTA_DECISIONS)
        ).increment();
    }

    public void recordEntitlementDuration(Duration duration) {
        if (duration != null && !duration.isNegative()) {
            entitlementTimer.record(duration);
        }
    }

    // =========================================================================
    // Backlog & Operational Gauges
    // =========================================================================

    public void updateCircuitBreakerState(boolean open) {
        circuitBreakerGauge.set(open ? 1 : 0);
    }

    public void updateRedisFallbackState(boolean fallbackActive) {
        redisFallbackGauge.set(fallbackActive ? 1 : 0);
    }

    public void updatePendingWebhooksCount(long count) {
        pendingWebhooksGauge.set(Math.max(0, count));
    }

    public void updateOverdueRenewalsCount(long count) {
        overdueRenewalsGauge.set(Math.max(0, count));
    }

    public void updateDeadLetterCount(long count) {
        deadLetterGauge.set(Math.max(0, count));
    }

    // =========================================================================
    // Operational Summary Extraction
    // =========================================================================

    public BillingOperationalSummaryDto getOperationalSummary() {
        long attempts = (long) paymentAttemptsCounter.count();
        long successes = (long) paymentSuccessesCounter.count();
        long failures = (long) paymentFailuresCounter.count();
        long verifFailures = (long) paymentVerificationFailuresCounter.count();
        long unknowns = (long) paymentUnknownOutcomesCounter.count();

        double successRate = attempts > 0 ? ((double) successes / attempts) * 100.0 : 100.0;
        double avgPaymentLatency = paymentTimer.count() > 0 ? paymentTimer.mean(java.util.concurrent.TimeUnit.MILLISECONDS) : 0.0;
        double avgWebhookLatency = webhookTimer.count() > 0 ? webhookTimer.mean(java.util.concurrent.TimeUnit.MILLISECONDS) : 0.0;

        String systemStatus = "HEALTHY";
        if (circuitBreakerGauge.get() == 1 || pendingWebhooksGauge.get() > 500 || overdueRenewalsGauge.get() > 100) {
            systemStatus = "DEGRADED";
        }
        if (failures > successes && attempts > 10) {
            systemStatus = "CRITICAL";
        }

        Map<String, Long> providerMap = new HashMap<>();
        paymentsByProvider.forEach((k, v) -> providerMap.put(k, v.get()));

        Map<String, Long> failureMap = new HashMap<>();
        failuresByCategory.forEach((k, v) -> failureMap.put(k, v.get()));

        return BillingOperationalSummaryDto.builder()
                .timestamp(LocalDateTime.now())
                .systemStatus(systemStatus)
                .paymentAttempts(attempts)
                .paymentSuccesses(successes)
                .paymentFailures(failures)
                .paymentVerificationFailures(verifFailures)
                .unknownPaymentOutcomes(unknowns)
                .paymentSuccessRate(Math.round(successRate * 100.0) / 100.0)
                .avgPaymentLatencyMs(Math.round(avgPaymentLatency * 10.0) / 10.0)
                .webhooksReceived((long) webhookReceivedCounter.count())
                .webhooksProcessed((long) webhookProcessedCounter.count())
                .webhookProcessingFailures((long) webhookFailuresCounter.count())
                .webhookSignatureFailures((long) webhookSignatureFailuresCounter.count())
                .webhookDuplicates((long) webhookDuplicatesCounter.count())
                .webhookRetries((long) webhookRetriesCounter.count())
                .avgWebhookLatencyMs(Math.round(avgWebhookLatency * 10.0) / 10.0)
                .subscriptionActivations((long) subActivationsCounter.count())
                .activationFailures((long) subActivationFailuresCounter.count())
                .successfulRenewals((long) subRenewalsCounter.count())
                .failedRenewals(overdueRenewalsGauge.get())
                .cancellations((long) subCancellationsCounter.count())
                .expirations((long) subExpirationsCounter.count())
                .refundsProcessed((long) refundSuccessesCounter.count())
                .refundFailures((long) refundFailuresCounter.count())
                .invoicesGenerated((long) invoiceGeneratedCounter.count())
                .invoiceDeliveryFailures((long) invoiceDeliveryFailuresCounter.count())
                .quotaEvaluations((long) quotaEvaluationsCounter.count())
                .quotaRejections(0L)
                .pendingWebhooksCount(pendingWebhooksGauge.get())
                .overdueRenewalsCount(overdueRenewalsGauge.get())
                .deadLetterJobsCount(deadLetterGauge.get())
                .redisFallbackActive(redisFallbackGauge.get() == 1)
                .paymentsByProvider(providerMap)
                .failuresByCategory(failureMap)
                .build();
    }

    // Helper to sanitize bounded values
    private String sanitize(String input, Set<String> allowedSet) {
        if (input == null || input.isBlank()) {
            return "UNKNOWN";
        }
        String normalized = input.trim().toUpperCase();
        return allowedSet.contains(normalized) ? normalized : "UNKNOWN";
    }

    private String sanitizeEventType(String eventType) {
        if (eventType == null || eventType.isBlank()) {
            return "unknown";
        }
        String clean = eventType.trim().toLowerCase();
        return switch (clean) {
            case "payment.captured", "order.paid", "payment.failed", "refund.processed", "refund.created", "subscription.halted" -> clean;
            default -> "other";
        };
    }

    private Counter getOrCreateTaggedCounter(String baseName, String tag1Key, String tag1Val, String tag2Key, String tag2Val) {
        String key = baseName + ":" + tag1Key + "=" + tag1Val + ":" + tag2Key + "=" + tag2Val;
        return taggedCounters.computeIfAbsent(key, k -> Counter.builder(baseName)
                .tag(tag1Key, tag1Val)
                .tag(tag2Key, tag2Val)
                .register(this.registry));
    }
}
