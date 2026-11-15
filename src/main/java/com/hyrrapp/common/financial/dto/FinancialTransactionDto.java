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
public class FinancialTransactionDto {
    private Long id;
    private String transactionReference;
    private String businessOperationId;
    private Long userId;
    private Long companyId;
    private String subscriptionReference;
    private String provider;
    private String providerOrderId;
    private String providerPaymentId;
    private BigDecimal amount;
    private String currency;
    private String transactionType;
    private String status;
    private String reconciliationStatus;
    private String idempotencyKey;
    private BigDecimal refundedAmount;
    private String failureReason;
    private Boolean entitlementApplied;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant completedAt;
}

