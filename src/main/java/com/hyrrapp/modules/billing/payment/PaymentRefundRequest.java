package com.hyrrapp.modules.billing.payment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Validated server-authoritative request passed to a PaymentProviderAdapter to initiate a refund.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRefundRequest {
    private String providerPaymentId;
    private String internalRefundNo;
    private Long transactionId;
    private BigDecimal amount;
    private String currency;
    private String reason;
    private String idempotencyKey;
}
