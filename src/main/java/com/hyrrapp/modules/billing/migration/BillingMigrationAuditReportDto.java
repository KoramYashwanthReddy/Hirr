package com.hyrrapp.modules.billing.migration;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingMigrationAuditReportDto {

    private long totalSubscriptionsAnalyzed;
    private long totalTransactionsAnalyzed;
    private long totalInvoicesAnalyzed;
    private long totalRefundsAnalyzed;
    private long totalPlansAnalyzed;

    private long duplicateActiveCompanySubscriptionCount;
    private long duplicateActiveUserSubscriptionCount;
    private long duplicateProviderPaymentIdCount;
    private long duplicateIdempotencyKeyCount;
    private long duplicateProviderRefundIdCount;
    private long orphanedPlanSubscriptionCount;
    private long violatingSubscriptionPriceCount;
    private long violatingTransactionAmountCount;
    private long violatingInvoiceAmountCount;

    @Builder.Default
    private List<Long> companyIdsWithDuplicates = new ArrayList<>();

    @Builder.Default
    private List<Long> userIdsWithDuplicates = new ArrayList<>();

    @Builder.Default
    private List<String> duplicateProviderPaymentIds = new ArrayList<>();

    @Builder.Default
    private List<String> duplicateIdempotencyKeys = new ArrayList<>();

    public boolean isCleanForIntegrityConstraints() {
        return duplicateActiveCompanySubscriptionCount == 0
                && duplicateActiveUserSubscriptionCount == 0
                && duplicateProviderPaymentIdCount == 0
                && duplicateIdempotencyKeyCount == 0
                && duplicateProviderRefundIdCount == 0
                && orphanedPlanSubscriptionCount == 0
                && violatingSubscriptionPriceCount == 0
                && violatingTransactionAmountCount == 0
                && violatingInvoiceAmountCount == 0;
    }
}

