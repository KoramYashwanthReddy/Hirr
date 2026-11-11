package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordLedgerTransactionRequest {

    private Long accountPositionId;
    private String walletReference;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;

    private Long creditAwardId;
    private String creditAwardReference;
    private Long referralSubmissionId;

    @NotNull
    private HirrCreditTransactionType transactionType;

    private HirrCreditSourceType sourceType;
    private RewardUnitType rewardUnitType;

    @NotNull
    private BigDecimal creditQuantity;

    private CreditRewardLifecycleState targetLifecycleState;

    private String policyReference;
    private Integer policyVersion;
    private String monetaryCorrelationRef;
    private Long compensatedTransactionId;
    private String relatedTransactionReference;
    private String sourceEventReference;

    @NotBlank
    private String reason;

    @NotBlank
    private String idempotencyKey;

    private Long actorUserId;
    private String actorRole;
}

