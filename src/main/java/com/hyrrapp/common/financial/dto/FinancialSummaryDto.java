package com.hyrrapp.common.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialSummaryDto {
    private long totalTransactions;
    private BigDecimal totalSettledVolume;
    private BigDecimal totalRefundedVolume;
    private BigDecimal netVolume;
    private long capturedCount;
    private long pendingCount;
    private long failedCount;
    private long refundPendingCount;
    private long refundedCount;
    private long requiresReviewCount;
    private long totalDiscrepancies;
    private long openDiscrepancies;
    private long resolvedDiscrepancies;
    private Map<String, Long> statusBreakdown;
    private Map<String, Long> reconciliationBreakdown;
}

