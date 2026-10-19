package com.hyrrapp.modules.billing.dto.superadmin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * High-level aggregated operational KPI metrics for the Super Admin Subscription Console.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminOperationsOverviewDto {

    // Subscriptions KPI
    private long totalSubscriptions;
    private long activeSubscriptions;
    private long trialingSubscriptions;
    private long inGracePeriodSubscriptions;
    private long pastDueSubscriptions;
    private long canceledSubscriptions;
    private long expiredSubscriptions;

    // Payments KPI
    private long totalTransactions;
    private long succeededTransactions;
    private long failedTransactions;
    private long pendingVerificationTransactions; // Unknown outcome
    private long refundedTransactions;

    // Recovery (Dunning) KPI
    private long openRecoveryCases;
    private long pendingRetryRecoveryCases;
    private long exhaustedRecoveryCases;
    private long activeGracePeriodRecoveryCases;

    // Renewals KPI
    private long upcomingRenewalsCount;
    private long failedRenewalsCount;

    // Refunds KPI
    private long pendingRefundsCount;
    private long completedRefundsCount;

    // Reconciliation KPI
    private long openDiscrepanciesCount;
    private long resolvedDiscrepanciesCount;

    // Webhooks KPI
    private long acceptedWebhooksCount;
    private long failedWebhooksCount;
    private long deadLetterWebhooksCount;

    // Background Jobs KPI
    private long pendingBackgroundJobs;
    private long runningBackgroundJobs;
    private long failedBackgroundJobs;

    // Data Freshness
    private LocalDateTime dataFreshnessTimestamp;
}
