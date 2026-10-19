package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.entity.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Authoritative, customer-safe representation of a payment transaction.
 * Strips internal secrets, signatures, raw webhooks, and private fraud signals.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerTransactionResponseDto {
    private Long id;
    private String transactionNo;
    private Long billingAccountId;
    private Long subscriptionId;
    private Long customerId;
    private PlanAudience customerType;
    private String customerName;
    private String customerEmail;
    private TransactionType transactionType;

    private Long planId;
    private String planName;

    private BigDecimal amount;
    private String currency;
    private PaymentProviderType provider;

    // Safe provider identifiers (no signatures or secret keys)
    private String providerOrderId;
    private String providerPaymentId;

    private TransactionStatus status;
    private String failureReason; // Safe customer-facing failure summary

    // Linked Invoice if available
    private Long invoiceId;
    private String invoiceNumber;

    // Refund tracking
    private boolean refunded;
    private BigDecimal refundedAmount;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
