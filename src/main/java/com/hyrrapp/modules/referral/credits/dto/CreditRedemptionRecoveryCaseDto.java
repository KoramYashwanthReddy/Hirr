package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionRecoveryState;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionWorkflowType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedemptionFailureClassification;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditRedemptionRecoveryCaseDto {
    private Long id;
    private String caseReference;
    private CreditRedemptionWorkflowType workflowType;
    private String operationReference;
    private String operationSubType;

    private Long accountPositionId;
    private String walletReference;
    private HirrCreditAccountType accountType;
    private Long companyId;
    private Long ownerUserId;

    private String businessResourceType;
    private Long businessResourceId;

    private BigDecimal expectedCredits;
    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;

    private String reservationReference;
    private String consumptionTxReference;
    private String releaseTxReference;
    private String compensationTxReference;

    private CreditRedemptionRecoveryState recoveryState;
    private CreditRedemptionRecoveryState previousRecoveryState;
    private RedemptionFailureClassification failureClassification;
    private String lastFailureCode;
    private String lastFailureReason;

    private Integer retryCount;
    private Integer maxRetries;
    private LocalDateTime nextRetryAt;
    private LocalDateTime lastRetryAt;

    private String idempotencyKey;
    private String correlationId;

    private String recoveryActionTaken;
    private String recoveryNotes;
    private LocalDateTime reconciledAt;
    private Long resolvedByUserId;

    private boolean idempotentReplay;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

