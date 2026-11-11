package com.hyrrapp.modules.referral.reconciliation.dto;

import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyCategory;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancySeverity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralBudgetDiscrepancyDto {
    private Long id;
    private String discrepancyReference;
    private Long reconciliationRunId;
    private String reconciliationReference;
    private Long companyId;
    private Long campaignId;
    private DiscrepancyCategory category;
    private DiscrepancySeverity severity;
    private String financialRecordType;
    private String financialRecordId;
    private BigDecimal expectedAmount;
    private BigDecimal observedAmount;
    private BigDecimal differenceAmount;
    private String currency;
    private DiscrepancyInvestigationStatus investigationStatus;
    private Long assignedToUserId;
    private String resolutionReason;
    private Long resolvedByUserId;
    private LocalDateTime resolvedAt;
    private String detectionEvidence;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

