package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import com.hyrrapp.modules.referral.credits.enums.ResumeCreditOperationType;
import com.hyrrapp.modules.referral.credits.enums.ResumeOperationBillingMode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeCreditOperationPreviewDto {
    private boolean eligible;
    private String decisionCode;
    private ResumeCreditOperationType operationType;
    private String operationDisplayName;
    private RedeemableFeatureType featureType;
    private String featureCode;
    private Long documentId;
    private Long resumeVersionId;
    private Long stagingId;
    private Long targetJobId;
    private ResumeOperationBillingMode billingMode;
    private boolean includedInSubscriptionQuota;
    private boolean coveredByAddonEntitlement;
    private boolean requiresCreditPayment;
    private String subscriptionPlanCode;
    private Integer allocatedMonthlyQuota;
    private Integer remainingMonthlyQuota;
    private Integer availableAddonUnits;
    private String walletReference;
    private BigDecimal availableCredits;
    private BigDecimal creditsRequired;
    private BigDecimal projectedAvailableCreditsAfter;
    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private List<String> violations;
}

