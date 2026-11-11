package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionOperationType;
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
public class CreditRedeemableSubscriptionPlanDto {
    private Long planId;
    private String planCode;
    private String planName;
    private String description;
    private PlanAudience audience;
    private BillingInterval billingInterval;
    private Long activeVersionId;
    private HirrCreditAccountType requiredAccountType;
    private boolean creditRedemptionEnabled;
    private boolean eligibleForAccount;
    private BigDecimal creditsRequired;
    private BigDecimal discountCredits;
    private BigDecimal availableCreditsInWallet;
    private boolean sufficientCredits;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private SubscriptionRedemptionOperationType recommendedOperationType;
    private List<String> ineligibilityReasons;
}

