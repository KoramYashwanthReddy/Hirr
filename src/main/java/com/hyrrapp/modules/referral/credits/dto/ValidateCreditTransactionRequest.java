package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateCreditTransactionRequest {

    @NotNull(message = "Transaction type is required")
    private HirrCreditTransactionType transactionType;

    @NotNull(message = "Account type is required")
    private HirrCreditAccountType accountType;

    private Long ownerUserId;
    private Long companyId;
    private HirrCreditSourceType sourceType;
    private String sourceReference;

    @NotNull(message = "Credit quantity is required")
    private BigDecimal creditQuantity;

    private String unitLabel;
    private BigDecimal currentAvailableCredits;
    private BigDecimal currentReservedCredits;
    private CreditRewardLifecycleState currentLifecycleState;
    private CreditRewardLifecycleState targetLifecycleState;
    private Boolean allowNegativeBalancePolicy;
    private Boolean duplicateIdempotencyKeyDetected;
    private Boolean accountFrozenForFraud;
    private String idempotencyKey;
}

