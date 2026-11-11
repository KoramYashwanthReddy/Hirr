package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditAdjustmentCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditRefundCalculationMode;
import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.enums.SpentCreditReversalPolicyMode;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditRefundPolicyDto {
    private Long id;
    private String policyCode;
    private Integer policyVersion;
    private String policyName;
    private String description;
    private CreditAdjustmentCategory adjustmentCategory;
    private String targetWorkflowType;
    private String targetFeatureType;
    private CreditReversalReasonType reasonType;
    private CreditRefundCalculationMode calculationMode;
    private BigDecimal maxRefundPercentage;
    private Integer cancellationWindowHours;
    private Boolean allowPartialRefund;
    private Boolean allowAfterBenefitStarted;
    private Boolean allowAfterBenefitCompleted;
    private SpentCreditReversalPolicyMode spentCreditReversalMode;
    private BigDecimal approvalRequiredThresholdCredits;
    private Boolean requireSeparationOfDuties;
    private String policyStatus;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private LocalDateTime createdAt;
}

