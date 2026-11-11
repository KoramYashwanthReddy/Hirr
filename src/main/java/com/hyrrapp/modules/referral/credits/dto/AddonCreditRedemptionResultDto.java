package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.billing.entitlement.EntitlementSource;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.referral.credits.enums.AddonRedemptionStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddonCreditRedemptionResultDto {
    private Long id;
    private String redemptionReference;
    private AddonRedemptionStatus redemptionStatus;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private String walletReference;
    private Long billingAccountId;
    private Long relatedSubscriptionId;
    private Long addonId;
    private String addonCode;
    private String addonName;
    private PlanAudience addonAudience;
    private String featureCode;
    private Integer requestedQuantity;
    private Integer grantedUnits;
    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private BigDecimal unitCreditPrice;
    private BigDecimal discountCredits;
    private BigDecimal creditsRequired;
    private BigDecimal remainingAvailableCredits;
    private String reservationReference;
    private String consumptionTxReference;
    private String compensationTxReference;
    private Long addonPurchaseId;
    private Long activatedEntitlementId;
    private EntitlementSource entitlementSource;
    private LocalDateTime effectiveFrom;
    private LocalDateTime expiresAt;
    private String failureCode;
    private String failureReason;
    private Integer retryCount;
    private String idempotencyKey;
    private boolean idempotentReplay;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}

