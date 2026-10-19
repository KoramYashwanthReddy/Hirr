package com.hyrrapp.modules.billing.dto.ledger;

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
public class FinancialLedgerMetricsDto {

    private long totalLedgerEntries;
    private long totalAccountsWithCredit;
    private Map<String, BigDecimal> totalOutstandingBalancesByCurrency;
    private Map<String, BigDecimal> lifetimeCreditsGrantedByCurrency;
    private Map<String, BigDecimal> lifetimeCreditsConsumedByCurrency;
    private long pendingAdjustmentsCount;
    private long openReconciliationDiscrepancies;
}
