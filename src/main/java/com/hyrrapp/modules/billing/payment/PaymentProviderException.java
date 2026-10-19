package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.Getter;

/**
 * Normalized application-level exception for payment provider operations.
 * Shields internal domain logic from provider-specific exceptions, leaking SDK types, or private secrets.
 */
@Getter
public class PaymentProviderException extends RuntimeException {

    private final PaymentProviderType provider;
    private final PaymentErrorCategory category;
    private final boolean transientError;

    public PaymentProviderException(PaymentProviderType provider, PaymentErrorCategory category, String message) {
        super(message);
        this.provider = provider;
        this.category = category;
        this.transientError = isCategoryTransient(category);
    }

    public PaymentProviderException(PaymentProviderType provider, PaymentErrorCategory category, String message, Throwable cause) {
        super(message, cause);
        this.provider = provider;
        this.category = category;
        this.transientError = isCategoryTransient(category);
    }

    private static boolean isCategoryTransient(PaymentErrorCategory category) {
        return category == PaymentErrorCategory.TIMEOUT
                || category == PaymentErrorCategory.PROVIDER_UNAVAILABLE
                || category == PaymentErrorCategory.RATE_LIMIT_EXCEEDED;
    }
}
