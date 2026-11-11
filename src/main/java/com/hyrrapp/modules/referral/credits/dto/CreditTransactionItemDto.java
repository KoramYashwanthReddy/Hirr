package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * User-facing transaction item projected from authoritative ledger entries (Module 72 Section 3 & 4).
 * Strips internal fraud signals and technical metadata, presenting clear business descriptions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditTransactionItemDto {

    private String transactionReference;
    private HirrCreditTransactionType transactionType;
    private CreditTransactionDisplayCategory displayCategory;
    private String displayTitle;
    private String displayDescription;

    private BigDecimal creditAmount;
    private BigDecimal signedCreditDelta;
    private String direction; // "CREDIT" or "DEBIT" or "HOLD"

    private BigDecimal availableBalanceAfter;
    private BigDecimal pendingBalanceAfter;
    private BigDecimal reservedBalanceAfter;

    private String transactionStatus;
    private String businessOperationReference;
    private String relatedTransactionReference;
    private String creditAwardReference;

    private LocalDateTime effectiveDate;
    private LocalDateTime expiryDate;
}

