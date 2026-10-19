package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Normalized result returned by a PaymentProviderAdapter after creating an order.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentOrderResult {
    private PaymentProviderType provider;
    private String providerOrderId;
    private BigDecimal amount;
    private String currency;
    private PaymentNormalizedStatus status;
    private String checkoutKeyId;
    private Map<String, Object> providerMetadata;
    private String rawResponse;
}
