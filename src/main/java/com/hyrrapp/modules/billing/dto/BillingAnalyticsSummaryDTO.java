package com.hyrrapp.modules.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingAnalyticsSummaryDTO {

    private String period;                 // e.g. "today", "last7days", "last30days", "thisMonth", "lastMonth", "thisQuarter", "thisYear", "custom"
    private String startDate;              // "YYYY-MM-DD"
    private String endDate;                // "YYYY-MM-DD"
    private String currency;               // e.g. "INR"
    private String taxPolicyNote;          // e.g. "All revenue figures represent gross transaction amounts. GST (18%) is calculated during invoicing."

    // 1. Financial Overview KPIs
    private BigDecimal grossCashCollected;
    private BigDecimal refundedAmount;
    private BigDecimal netCashCollected;
    private BigDecimal outstandingInvoiceAmount;
    private BigDecimal mrr;                // Monthly Recurring Revenue (defensible calculation from active recurring subs)
    private BigDecimal arr;                // Annualized Recurring Revenue (MRR * 12)

    // Previous Period Comparisons (% change)
    private Double grossCashGrowthPercent;
    private Double netCashGrowthPercent;
    private Double mrrGrowthPercent;
    private Double activeSubscribersGrowthPercent;
    private Double churnRatePercent;

    // 2. Subscription Metrics
    private long totalSubscriptions;
    private long activeSubscriptions;
    private long trialingSubscriptions;
    private long gracePeriodSubscriptions;
    private long cancelScheduledSubscriptions;
    private long canceledSubscriptions;
    private long expiredSubscriptions;
    private long newSubscriptions;

    // Customer Type Distribution
    private long companySubscribersCount;
    private long individualSubscribersCount;
    private BigDecimal companyRevenueShare;
    private BigDecimal individualRevenueShare;

    // 3. Payment & Refund Performance
    private long totalPaymentAttempts;
    private long successfulPaymentsCount;
    private long failedPaymentsCount;
    private long pendingPaymentsCount;
    private double paymentFailureRatePercent;
    private long totalRefundsCount;
    private long successfulRefundsCount;
    private long pendingRefundsCount;
    private long failedRefundsCount;
    private Map<String, Object> providerDistribution; // e.g. {"RAZORPAY": {"count": 15, "revenue": 105000.00}}

    // 4. Renewal & Churn Metrics
    private long renewalAttempts;
    private long successfulRenewals;
    private long failedRenewals;
    private double renewalSuccessRatePercent;
    private long scheduledCancellations;
    private long completedCancellations;

    // 5. Usage Tracking Analytics
    private Map<String, Object> usageAnalytics;

    // 6. Detailed Data Series & Breakdowns
    private List<PlanPerformanceDTO> planPerformance;
    private List<RevenueTimeSeriesPointDTO> timeSeries;
}
