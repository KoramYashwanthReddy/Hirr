package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Normalized refund result returned by a PaymentProviderAdapter.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRefundResult {
    private PaymentProviderType provider;
    private String providerRefundId;
    private String providerPaymentId;
    private BigDecimal amount;
    private String currency;
    private PaymentNormalizedStatus status;
    private String rawResponse;
}
