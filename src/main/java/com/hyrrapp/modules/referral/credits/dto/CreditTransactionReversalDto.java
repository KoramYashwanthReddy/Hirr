package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Result DTO for a transaction reversal via compensating ledger entry.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditTransactionReversalDto {

    private String compensatingTransactionReference;
    private String originalTransactionReference;
    private Long accountPositionId;
    private String walletReference;
    private Long ownerUserId;
    private Long companyId;

    private HirrCreditTransactionType compensatingTransactionType;
    private BigDecimal reversalAmount;
    private BigDecimal cumulativeReversedAmount;
    private BigDecimal originalTransactionAmount;

    private BigDecimal walletAvailableCreditsAfter;
    private BigDecimal walletPendingCreditsAfter;
    private BigDecimal walletRedeemedCreditsAfter;
    private BigDecimal walletReversedCreditsAfter;

    private CreditReversalReasonType reversalReasonType;
    private String reversalReasonNotes;
    private boolean idempotentReplay;
    private LocalDateTime reversedAt;
}

