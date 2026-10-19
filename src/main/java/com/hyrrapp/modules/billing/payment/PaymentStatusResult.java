package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Normalized payment status result retrieved from a provider.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentStatusResult {
    private PaymentProviderType provider;
    private String providerOrderId;
    private String providerPaymentId;
    private BigDecimal amount;
    private String currency;
    private PaymentNormalizedStatus status;
    private boolean signatureVerified;
    private PaymentErrorCategory failureCategory;
    private String failureReason;
    private String rawResponse;
}
