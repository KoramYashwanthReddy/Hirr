package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HirrCreditLedgerTransactionDto {

    private Long id;
    private String transactionReference;
    private Long accountPositionId;
    private String walletReference;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private Long creditAwardId;
    private String creditAwardReference;
    private Long referralSubmissionId;
    private HirrCreditTransactionType transactionType;
    private HirrCreditSourceType sourceType;
    private RewardUnitType rewardUnitType;
    private BigDecimal creditQuantity;
    private BigDecimal pendingBefore;
    private BigDecimal pendingAfter;
    private BigDecimal availableBefore;
    private BigDecimal availableAfter;
    private BigDecimal reservedBefore;
    private BigDecimal reservedAfter;
    private CreditRewardLifecycleState lifecycleStateBefore;
    private CreditRewardLifecycleState lifecycleStateAfter;
    private String policyReference;
    private Integer policyVersion;
    private String monetaryCorrelationRef;
    private Long compensatedTransactionId;
    private BigDecimal signedCreditDelta;
    private String relatedTransactionReference;
    private String transactionStatus;
    private String sourceEventReference;
    private String reason;
    private String idempotencyKey;
    private Long actorUserId;
    private String actorRole;
    private LocalDateTime createdAt;
}

