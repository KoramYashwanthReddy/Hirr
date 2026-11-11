package com.hyrrapp.modules.referral.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditLedgerSummaryDto {

    private BigDecimal totalCreditsAwarded;
    private BigDecimal totalCreditsMatured;
    private BigDecimal totalCreditsReserved;
    private BigDecimal totalCreditsConsumed;
    private BigDecimal totalCreditsExpired;
    private BigDecimal totalCreditsReversed;
    private BigDecimal netCirculatingCredits;
    private long totalTransactionsCount;
    private String unit; // "HC"
    private List<TransactionTypeBreakdownDto> breakdownByType;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransactionTypeBreakdownDto {
        private String transactionType;
        private String displayName;
        private BigDecimal totalQuantity;
        private long count;
        private boolean balanceIncreasing;
    }
}

