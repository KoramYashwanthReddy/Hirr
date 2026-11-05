package com.hyrrapp.modules.billing.payment;

import lombok.Builder;
import lombok.Getter;

import java.util.Set;

/**
 * Immutable capabilities matrix exposed by a payment provider adapter.
 */
@Getter
@Builder
public class PaymentProviderCapabilities {
    private final boolean supportsOrderCreation;
    private final boolean supportsStatusQuery;
    private final boolean supportsRefunds;
    private final boolean supportsWebhooks;
    private final boolean supportsIdempotency;
    private final boolean supportsRecurring;
    private final Set<String> supportedCurrencies;
    private final Set<String> supportedPaymentMethods;

    public boolean supportsCurrency(String currency) {
        if (currency == null) return false;
        return supportedCurrencies != null && supportedCurrencies.contains(currency.toUpperCase());
    }
}
