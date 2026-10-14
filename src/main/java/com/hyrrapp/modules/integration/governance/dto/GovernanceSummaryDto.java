package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.IntegrityVerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceSummaryDto {
    private long totalAuditRecords;
    private long totalSecurityEvents;
    private long activePoliciesCount;
    private long legalHoldCount;
    private long criticalSeverityCount;
    private long failureOutcomeCount;
    private IntegrityVerificationStatus chainIntegrityStatus;
    private LocalDateTime lastIntegrityVerifiedAt;
    private long eligibleForRetentionCount;
}
