package com.hyrrapp.modules.billing.checkout;

/** Signals an expired checkout after its expiry and reservation release have been persisted. */
public class CheckoutSessionExpiredException extends IllegalStateException {

    public CheckoutSessionExpiredException(String message) {
        super(message);
    }
}
