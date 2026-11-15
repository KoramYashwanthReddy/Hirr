package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionInvestigationStatsResponse {
    private long totalTransactions;
    private long succeededTransactions;
    private long failedTransactions;
    private long pendingTransactions;
    private long activeInvestigations;
    private long discrepanciesFlagged;
    private long invoicesAvailable;
    private long receiptsIssued;
}

