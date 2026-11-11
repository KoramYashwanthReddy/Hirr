package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralReadinessSummaryDto {
    private String overallStatus;
    private int verifiedExistingCount;
    private int partiallyImplementedCount;
    private int readyForExtensionCount;
    private int missingCount;
    private int blockedCount;
    private int totalComponents;

    private int totalModules;
    private int completedModules;
    private int readyModules;
    private int blockedModules;

    private int totalRisks;
    private int criticalRisks;
    private int highRisks;
    private int mediumRisks;

    private int openFindingsCount;
    private int remediatedFindingsCount;
    private int verifiedFindingsCount;

    private LocalDateTime lastVerificationTimestamp;
    private String architectureRuntime;
    private String activeProfile;
    private boolean multiTenantSchemaSeparationVerified;
    private boolean financialLedgerIntegrityVerified;
    private boolean deterministicEngineConstrained;
}

