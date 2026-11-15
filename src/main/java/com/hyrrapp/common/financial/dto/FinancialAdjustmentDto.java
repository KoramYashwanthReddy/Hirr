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
public class FinancialAdjustmentDto {
    private Long id;
    private String adjustmentReference;
    private String transactionReference;
    private String adjustmentType;
    private BigDecimal amount;
    private String currency;
    private String rationale;
    private String performedBy;
    private String approvedBy;
    private Instant createdAt;
}

