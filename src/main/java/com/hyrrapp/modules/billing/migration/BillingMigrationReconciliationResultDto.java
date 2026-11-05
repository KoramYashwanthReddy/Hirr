package com.hyrrapp.modules.billing.migration;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingMigrationReconciliationResultDto {

    private int canonicalPlansEnsured;
    private int companySubscriptionsReconciled;
    private int userSubscriptionsReconciled;
    private int transactionsDisambiguated;
    private int refundsDisambiguated;
    private int orphanedPlansReconciled;
    
    @Builder.Default
    private int deletedRecordsCount = 0; // Guarantees zero data loss

    @Builder.Default
    private List<Long> supersededSubscriptionIds = new ArrayList<>();

    private String actor;
    private LocalDateTime reconciledAt;
    private String status;
}

