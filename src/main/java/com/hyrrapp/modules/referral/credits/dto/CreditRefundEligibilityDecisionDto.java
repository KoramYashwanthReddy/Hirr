package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditRefundEligibilityDecisionDto {
    private boolean eligible;
    private CreditAdjustmentCategory resolvedAdjustmentCategory;
    private String workflowType;
    private String featureType;
    private Long accountPositionId;
    private String walletReference;
    private Long companyId;
    private Long ownerUserId;
    private String originalOperationReference;
    private String originalAwardReference;
    private String originalReservationReference;
    private String originalLedgerTxReference;
    private BigDecimal originalCreditAmount;
    private BigDecimal previouslyRefundedAmount;
    private BigDecimal remainingReversibleAmount;
    private BigDecimal requestedCreditAmount;
    private BigDecimal eligibleCreditAmount;
    private BigDecimal unspentReversibleAmount;
    private BigDecimal projectedUnrecoveredDeficitAmount;
    private BigDecimal unusedBenefitRatio;
    private boolean benefitStarted;
    private boolean benefitCompleted;
    private String policyCode;
    private Integer policyVersion;
    private CreditRefundCalculationMode calculationMode;
    private SpentCreditReversalPolicyMode spentCreditHandlingMode;
    private CreditReversalDisposition reversalDisposition;
    private boolean approvalRequired;
    private boolean manualReviewRequired;
    private String ineligibilityCode;
    private String eligibilitySummary;
}

