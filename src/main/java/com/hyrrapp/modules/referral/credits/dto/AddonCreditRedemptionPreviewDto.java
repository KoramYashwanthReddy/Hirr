package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.PricingPolicyScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddonCreditRedemptionPreviewDto {
    private boolean eligible;
    private String decisionCode;
    private Long addonId;
    private String addonCode;
    private String addonName;
    private PlanAudience addonAudience;
    private BillingInterval billingType;
    private String featureCode;
    private EntitlementValueType entitlementValueType;
    private Integer requestedQuantity;
    private Integer grantedUnits;
    private Long relatedSubscriptionId;
    private String activeSubscriptionPlanCode;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private String walletReference;
    private BigDecimal availableCredits;
    private BigDecimal unitCreditPrice;
    private BigDecimal discountCreditAmount;
    private BigDecimal totalCreditsRequired;
    private BigDecimal projectedAvailableCreditsAfter;
    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private PricingPolicyScope pricingScopeResolved;
    private LocalDateTime quoteExpiresAt;
    private LocalDateTime projectedEffectiveFrom;
    private LocalDateTime projectedExpiresAt;
    private List<String> violations;
}

