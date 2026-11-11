package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditAdjustmentCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditRefundCalculationMode;
import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.enums.SpentCreditReversalPolicyMode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCreditRefundPolicyRequest {

    @NotBlank(message = "policyCode is required")
    private String policyCode;

    @NotBlank(message = "policyName is required")
    private String policyName;

    private String description;

    @NotNull(message = "adjustmentCategory is required")
    private CreditAdjustmentCategory adjustmentCategory;

    @NotBlank(message = "targetWorkflowType is required")
    private String targetWorkflowType;

    private String targetFeatureType;

    private CreditReversalReasonType reasonType;

    @NotNull(message = "calculationMode is required")
    private CreditRefundCalculationMode calculationMode;

    @DecimalMin(value = "0.00")
    @DecimalMax(value = "100.00")
    private BigDecimal maxRefundPercentage;

    private Integer cancellationWindowHours;

    private Boolean allowPartialRefund;

    private Boolean allowAfterBenefitStarted;

    private Boolean allowAfterBenefitCompleted;

    private SpentCreditReversalPolicyMode spentCreditReversalMode;

    @DecimalMin(value = "0.00")
    private BigDecimal approvalRequiredThresholdCredits;

    private Boolean requireSeparationOfDuties;
}

