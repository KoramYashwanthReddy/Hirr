package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import com.hyrrapp.modules.referral.credits.enums.ResumeCreditBillingStatus;
import com.hyrrapp.modules.referral.credits.enums.ResumeCreditOperationStatus;
import com.hyrrapp.modules.referral.credits.enums.ResumeCreditOperationType;
import com.hyrrapp.modules.referral.credits.enums.ResumeOperationBillingMode;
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
public class ResumeCreditOperationResultDto {
    private Long id;
    private String operationReference;
    private ResumeCreditOperationType operationType;
    private RedeemableFeatureType featureType;
    private String featureCode;
    private ResumeOperationBillingMode billingMode;
    private ResumeCreditOperationStatus operationStatus;
    private ResumeCreditBillingStatus billingStatus;
    private Long ownerUserId;
    private String walletReference;
    private Long documentId;
    private Long resumeVersionId;
    private Long stagingId;
    private Long targetJobId;
    private Long processingJobId;
    private String processingJobKey;
    private String processingJobStatus;
    private Long quotaUsageOperationId;
    private Long addonPurchaseId;
    private Long enrichmentOperationId;
    private String enrichmentKey;
    private String subscriptionPlanCode;
    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private BigDecimal creditsRequired;
    private BigDecimal creditsReserved;
    private BigDecimal creditsConsumed;
    private BigDecimal remainingAvailableCredits;
    private Integer remainingMonthlyQuota;
    private String reservationReference;
    private String consumptionLedgerTxRef;
    private String reversalLedgerTxRef;
    private String idempotencyKey;
    private boolean idempotentReplay;
    private boolean reconciliationRequired;
    private String failureCode;
    private String failureReason;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime settledAt;
    private LocalDateTime createdAt;
}

