package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionWorkflowType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditReconciliationFindingDto {
    private Long id;
    private String findingReference;
    private Long runId;
    private String runReference;
    private String discrepancyKey;

    private CreditReconciliationCategory category;
    private String discrepancyType;
    private String severity;
    private CreditRedemptionWorkflowType workflowType;

    private Long accountPositionId;
    private String walletReference;
    private Long companyId;
    private Long ownerUserId;

    private String operationReference;
    private String reservationReference;
    private String ledgerTxReference;
    private String businessResourceType;
    private Long businessResourceId;

    private BigDecimal expectedCredits;
    private BigDecimal actualCredits;
    private BigDecimal creditDiscrepancyDelta;

    private CreditReconciliationFindingStatus resolutionStatus;
    private String correctiveActionTaken;
    private String correctiveTxReference;
    private String description;
    private String evidenceSummary;

    private Long resolvedByUserId;
    private LocalDateTime resolvedAt;
    private String resolutionNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

