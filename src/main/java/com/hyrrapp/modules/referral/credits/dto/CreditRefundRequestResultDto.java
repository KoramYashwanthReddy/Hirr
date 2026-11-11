package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditRefundRequestResultDto {
    private Long id;
    private String requestReference;
    private CreditAdjustmentCategory adjustmentCategory;
    private String workflowType;
    private String featureType;
    private Long accountPositionId;
    private String walletReference;
    private HirrCreditAccountType accountType;
    private Long companyId;
    private Long ownerUserId;
    private String originalOperationReference;
    private String originalAwardReference;
    private String originalReservationReference;
    private String originalLedgerTxReference;
    private String businessResourceType;
    private Long businessResourceId;
    private BigDecimal originalCreditAmount;
    private BigDecimal previouslyRefundedAmount;
    private BigDecimal requestedCreditAmount;
    private BigDecimal eligibleCreditAmount;
    private BigDecimal approvedCreditAmount;
    private BigDecimal unspentReversedAmount;
    private BigDecimal unrecoveredDeficitAmount;
    private BigDecimal unusedBenefitRatio;
    private Boolean benefitStarted;
    private Boolean benefitCompleted;
    private Boolean entitlementRevoked;
    private String policyCode;
    private Integer policyVersion;
    private CreditRefundCalculationMode calculationMode;
    private SpentCreditReversalPolicyMode spentCreditHandlingMode;
    private CreditReversalDisposition reversalDisposition;
    private CreditRefundRequestStatus requestStatus;
    private CreditReversalReasonType reasonType;
    private String reasonNotes;
    private String eligibilitySummary;
    private String failureCode;
    private String failureReason;
    private Boolean approvalRequired;
    private Long requestedByUserId;
    private String requestedByRole;
    private Long reviewedByUserId;
    private String reviewedByRole;
    private LocalDateTime reviewedAt;
    private String reviewNotes;
    private String compensatingLedgerTxReference;
    private String reservationReleaseTxReference;
    private BigDecimal walletAvailableCreditsAfter;
    private BigDecimal walletPendingCreditsAfter;
    private BigDecimal walletReservedCreditsAfter;
    private BigDecimal walletUnrecoveredDeficitAfter;
    private Boolean walletRecoveryRestrictionActiveAfter;
    private boolean idempotentReplay;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
}

