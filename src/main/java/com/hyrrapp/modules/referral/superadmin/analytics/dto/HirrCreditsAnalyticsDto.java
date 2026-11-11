package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Authoritative financial movements from immutable Hirr Credits ledger and account positions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HirrCreditsAnalyticsDto {

    // Period movement totals from hirr_credit_ledger_transactions
    @Builder.Default
    private BigDecimal creditsAwarded = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal creditsRedeemed = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal creditsReserved = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal creditsReleased = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal creditsExpired = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal creditsReversed = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal creditsAdjusted = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal netCreditFlow = BigDecimal.ZERO;

    // Snapshot position balances from hirr_credit_account_positions
    @Builder.Default
    private BigDecimal totalAvailableBalance = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalPendingBalance = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalReservedBalance = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalExpiredBalance = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalReversedBalance = BigDecimal.ZERO;

    private long activeWalletsCount;
    private long totalLedgerTransactionsCount;
}

