package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditStatementPeriodType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Authoritative Credit Wallet Statement DTO summarizing activity over a period (Module 72 Section 6 & 7).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditWalletStatementDto {

    private String statementReference;
    private Long accountPositionId;
    private String walletReference;
    private HirrCreditAccountType accountType;
    private Long companyId;
    private Long ownerUserId;

    private CreditStatementPeriodType periodType;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;

    private BigDecimal openingAvailableCredits;
    private BigDecimal openingPendingCredits;
    private BigDecimal openingReservedCredits;

    private BigDecimal closingAvailableCredits;
    private BigDecimal closingPendingCredits;
    private BigDecimal closingReservedCredits;

    private BigDecimal totalCreditsEarned;
    private BigDecimal totalCreditsMatured;
    private BigDecimal totalCreditsConsumed;
    private BigDecimal totalCreditsRefunded;
    private BigDecimal totalCreditsReversed;
    private BigDecimal totalCreditsExpired;
    private BigDecimal netAvailableDelta;

    private Integer totalTransactionsCount;
    private BigDecimal unrecoveredDeficitAmount;
    private Boolean recoveryRestrictionActive;

    private List<CreditTransactionItemDto> transactions;
    private LocalDateTime generatedAt;
    private String denomination; // Always "HIRR_CREDITS"
}

