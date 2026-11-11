package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.PricingPolicyScope;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionOperationType;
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
public class SubscriptionCreditRedemptionPreviewDto {
    private boolean eligible;
    private String decisionCode;
    private Long planId;
    private String planCode;
    private String planName;
    private Long planVersionId;
    private PlanAudience planAudience;
    private BillingInterval billingInterval;
    private SubscriptionRedemptionOperationType operationType;
    private Long existingSubscriptionId;
    private String existingPlanCode;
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
    private LocalDateTime projectedPeriodStart;
    private LocalDateTime projectedPeriodEnd;
    private List<String> violations;
}

