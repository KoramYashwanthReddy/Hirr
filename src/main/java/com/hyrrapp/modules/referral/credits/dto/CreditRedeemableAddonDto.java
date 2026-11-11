package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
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
public class CreditRedeemableAddonDto {
    private Long addonId;
    private String addonCode;
    private String addonName;
    private String description;
    private String category;
    private PlanAudience audience;
    private BillingInterval billingType;
    private String featureCode;
    private EntitlementValueType entitlementValueType;
    private Integer quantityUnitsPerPack;
    private Boolean requiresActiveSubscription;
    private Boolean allowStacking;
    private Integer maxQuantityPerRedemption;
    private Integer defaultDurationDays;
    private HirrCreditAccountType requiredAccountType;
    private boolean creditRedemptionEnabled;
    private boolean eligibleForAccount;
    private BigDecimal unitCreditsRequired;
    private BigDecimal discountCredits;
    private BigDecimal availableCreditsInWallet;
    private boolean sufficientCreditsForSinglePack;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private List<String> ineligibilityReasons;
}

