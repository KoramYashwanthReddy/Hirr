package com.hyrrapp.modules.billing.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialMonitoringDashboardDto {

    private LocalDateTime generatedAt;
    private PaymentMetricsSummary paymentMetrics;
    private SubscriptionMetricsSummary subscriptionMetrics;
    private RefundMetricsSummary refundMetrics;
    private InvoiceMetricsSummary invoiceMetrics;
    private ReconciliationMetricsSummary reconciliationMetrics;
    private BackgroundProcessingMetricsSummary backgroundProcessingMetrics;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentMetricsSummary {
        private long totalAttempts;
        private long successfulPayments;
        private long failedPayments;
        private long pendingPayments;
        private double successRatePercentage;
        private double failureRatePercentage;
        private Map<String, BigDecimal> volumeByCurrency;
        private long duplicatePaymentDetections;
        private long verificationFailures;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscriptionMetricsSummary {
        private long activeSubscriptions;
        private long pendingSubscriptions;
        private long expiredSubscriptions;
        private long cancelledSubscriptions;
        private long inGracePeriodSubscriptions;
        private long totalRenewals;
        private long failedRenewals;
        private long planChanges;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RefundMetricsSummary {
        private long totalRequests;
        private long completedRefunds;
        private long failedRefunds;
        private long pendingRefunds;
        private Map<String, BigDecimal> volumeByCurrency;
        private long partialRefunds;
        private long reconciliationDiscrepancies;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceMetricsSummary {
        private long totalInvoices;
        private long paidInvoices;
        private long outstandingInvoices;
        private long overdueInvoices;
        private Map<String, BigDecimal> totalsByCurrency;
        private Map<String, BigDecimal> refundTotalsByCurrency;
        private String ledgerConsistencyStatus;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReconciliationMetricsSummary {
        private long totalRuns;
        private long successfulRuns;
        private long failedRuns;
        private long recordsExamined;
        private long matchingRecords;
        private long openDiscrepancies;
        private Map<String, Long> discrepanciesBySeverity;
        private Map<String, Long> discrepanciesByCategory;
        private long averageDurationMs;
        private Long oldestUnresolvedDiscrepancyAgeHours;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BackgroundProcessingMetricsSummary {
        private long pendingOutboxEvents;
        private long failedOutboxEvents;
        private long deadLetterOutboxEvents;
        private Long oldestPendingEventAgeSeconds;
        private long relayFailures;
        private Map<String, Map<String, Object>> scheduledJobsTelemetry;
    }
}

