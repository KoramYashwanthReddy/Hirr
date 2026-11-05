package com.hyrrapp.notification.quality;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Module 32: Formal Delivery Quality Metrics Contract.
 * Every metric has an unambiguous numerator and denominator, timestamp window, and data source.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationQualityMetricsResponse {

    private String window;
    private LocalDateTime from;
    private LocalDateTime to;
    private Long tenantId;

    // Decision stage counts
    private long totalDecisions;
    private long eligibleCount;
    private long deferredCount;
    private long suppressedCount;
    private long rejectedCount;
    private long ineligibleCount;

    // Dispatch & Delivery stage counts
    private long dispatchAttemptCount;
    private long providerAcceptedCount;
    private long confirmedDeliveredCount;
    private long terminalFailedCount;

    // Recipient engagement counts
    private long inAppNotificationsCreated;
    private long inAppReadCount;

    // Idempotency & Reliability counts
    private long duplicateDeliveriesPrevented;

    // Feedback counts
    private long totalFeedbackCount;
    private long helpfulFeedbackCount;
    private long unhelpfulFeedbackCount;
    private long irrelevantFeedbackCount;
    private long unwantedFeedbackCount;

    // Derived Quality Rates (0.0 to 1.0)
    private double providerAcceptanceRate;
    private double confirmedDeliveryRate;
    private double terminalFailureRate;
    private double suppressionRate;
    private double deferralRate;
    private double readEngagementRate;
    private double feedbackHelpfulRate;

    // Diagnostic category breakdown
    private Map<String, Long> failureCategories;
    private Map<String, Long> suppressionReasons;
}

