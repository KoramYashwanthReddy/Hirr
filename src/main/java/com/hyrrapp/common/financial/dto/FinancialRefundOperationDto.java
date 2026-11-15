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
public class FinancialRefundOperationDto {
    private Long id;
    private String refundReference;
    private String transactionReference;
    private BigDecimal requestedAmount;
    private String currency;
    private String reason;
    private String providerRefundId;
    private String status;
    private String requestedBy;
    private String approvedBy;
    private Instant approvedAt;
    private Instant createdAt;
    private Instant completedAt;
}

