package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Authoritative execution result for a recruitment feature activation or credit redemption (Module 69).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentFeatureCreditResultDto {

    private Long id;
    private String redemptionReference;
    private RecruitmentCreditFeatureOperationType operationType;
    private String operationDisplayName;
    private RedeemableFeatureType featureType;
    private String featureCode;
    private RecruitmentFeatureBillingMode billingMode;
    private RecruitmentFeatureRedemptionStatus redemptionStatus;
    private RecruitmentFeatureActivationStatus activationStatus;

    private Long companyId;
    private Long ownerUserId;
    private HirrCreditAccountType accountType;
    private String walletReference;

    private Long targetJobId;
    private String targetJobTitle;
    private Boolean jobFeaturedActive;
    private Long targetCampaignId;
    private String targetCampaignCode;
    private Long targetCampaignJobId;
    private Long promotionId;
    private String promotionTier;
    private Long addonPurchaseId;

    private String subscriptionPlanCode;
    private Integer requestedQuantity;
    private Integer grantedDurationDays;
    private Integer priorityBoostDelta;
    private boolean extensionApplied;
    private LocalDateTime previousExpiresAt;
    private LocalDateTime effectiveFrom;
    private LocalDateTime expiresAt;

    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private BigDecimal unitCreditPrice;
    private BigDecimal discountCredits;
    private BigDecimal creditsRequired;
    private BigDecimal creditsReserved;
    private BigDecimal creditsConsumed;
    private BigDecimal remainingAvailableCredits;

    private String reservationReference;
    private String consumptionLedgerTxRef;
    private String reversalLedgerTxRef;

    private boolean idempotentReplay;
    private boolean reconciliationRequired;
    private String failureCode;
    private String failureReason;

    private LocalDateTime activatedAt;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;
}

