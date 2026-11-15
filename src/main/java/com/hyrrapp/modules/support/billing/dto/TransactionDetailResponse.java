package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionDetailResponse {
    private Long id;
    private String transactionNo;
    private Long customerId;
    private String customerType;
    private String customerName;
    private String customerEmail;
    private Long subscriptionId;
    private Long billingAccountId;
    private Long planId;
    private Long addonId;
    private BigDecimal amount;
    private String currency;
    private String provider;
    private String providerOrderId;
    private String providerPaymentId;
    private String status;
    private String maskedPaymentMethod;
    private String failureCode;
    private String failureReason;
    private String idempotencyKey;
    private LocalDateTime lastStatusCheckAt;
    private String verificationOutcome;
    private String verificationMethod;
    private String verificationDiscrepancy;
    private LocalDateTime verifiedAt;
    private String verifiedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Associated Entities
    private Long associatedInvoiceId;
    private String associatedInvoiceNumber;
    private String associatedInvoiceStatus;
    private Long associatedReceiptId;
    private String associatedReceiptNumber;
    private String associatedReceiptStatus;
    private Long activeInvestigationId;
    private String activeInvestigationReference;
    private String activeInvestigationStatus;
    private Long associatedCaseId;
    private String associatedCaseReference;
}

