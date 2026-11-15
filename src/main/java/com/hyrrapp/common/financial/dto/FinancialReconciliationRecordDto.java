package com.hyrrapp.common.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReconciliationRecordDto {
    private Long id;
    private String recordId;
    private String runReference;
    private String transactionReference;
    private String providerTransactionId;
    private BigDecimal internalAmount;
    private BigDecimal providerAmount;
    private String currency;
    private String outcome;
    private String discrepancyDetails;
    private String resolutionStatus;
    private String resolutionNotes;
    private String resolvedBy;
    private Instant resolvedAt;
    private Instant createdAt;
}

