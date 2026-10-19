package com.hyrrapp.modules.billing.security.verification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Command representing a payment verification request from customer callback,
 * webhook, reconciliation scheduler, or administrative recovery.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentVerificationCommand {

    private String checkoutReference;
    private String transactionNo;
    private String providerOrderId;
    private String providerPaymentId;
    private String providerSignature;

    /**
     * Optional expected amount for client-to-server sanity checks;
     * authoritative check is always performed against persisted transaction/snapshot.
     */
    private BigDecimal expectedAmount;
    private String expectedCurrency;

    private Long billingAccountId;
    private boolean adminOverride;
    private String auditReason;
}
