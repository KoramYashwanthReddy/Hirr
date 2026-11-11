package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.billing.dto.SubscriptionEntitlementDto;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionOperationType;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionStatus;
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
public class SubscriptionCreditRedemptionResultDto {
    private Long id;
    private String redemptionReference;
    private SubscriptionRedemptionStatus redemptionStatus;
    private SubscriptionRedemptionOperationType operationType;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private String walletReference;
    private Long billingAccountId;
    private Long planId;
    private String planCode;
    private String planName;
    private Long planVersionId;
    private PlanAudience planAudience;
    private BillingInterval billingInterval;
    private Long existingSubscriptionId;
    private Long activatedSubscriptionId;
    private SubscriptionStatus subscriptionStatus;
    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private BigDecimal creditsRequired;
    private BigDecimal remainingAvailableCredits;
    private String reservationReference;
    private String consumptionTxReference;
    private String compensationTxReference;
    private Integer entitlementsProvisionedCount;
    private List<SubscriptionEntitlementDto> provisionedEntitlements;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String failureCode;
    private String failureReason;
    private Integer retryCount;
    private String idempotencyKey;
    private boolean idempotentReplay;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}

