package com.hyrrapp.modules.billing.observability.metrics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * High-level aggregated operational telemetry summary for billing, payments, and lifecycle health.
 * Serves real-time SRE dashboards and administrative health monitoring.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingOperationalSummaryDto {

    private LocalDateTime timestamp;
    private String systemStatus; // HEALTHY, DEGRADED, CRITICAL

    // Payment Telemetry
    private long paymentAttempts;
    private long paymentSuccesses;
    private long paymentFailures;
    private long paymentVerificationFailures;
    private long unknownPaymentOutcomes;
    private double paymentSuccessRate;
    private double avgPaymentLatencyMs;

    // Webhook Telemetry
    private long webhooksReceived;
    private long webhooksProcessed;
    private long webhookProcessingFailures;
    private long webhookSignatureFailures;
    private long webhookDuplicates;
    private long webhookRetries;
    private double avgWebhookLatencyMs;

    // Subscription & Lifecycle Telemetry
    private long subscriptionActivations;
    private long activationFailures;
    private long successfulRenewals;
    private long failedRenewals;
    private long cancellations;
    private long expirations;

    // Financial & Operations
    private long refundsProcessed;
    private long refundFailures;
    private long invoicesGenerated;
    private long invoiceDeliveryFailures;
    private long quotaEvaluations;
    private long quotaRejections;

    // Backlog Gauges
    private long pendingWebhooksCount;
    private long overdueRenewalsCount;
    private long deadLetterJobsCount;
    private boolean redisFallbackActive;

    // Category Breakdowns (low-cardinality)
    private Map<String, Long> paymentsByProvider;
    private Map<String, Long> failuresByCategory;
}
