package com.hyrrapp.modules.billing.security.verification;

import lombok.Getter;

/**
 * Security exception thrown when payment cryptographic verification,
 * fail-closed checks, or subscription activation safeguards are violated.
 */
@Getter
public class PaymentVerificationSecurityException extends SecurityException {

    private final PaymentVerificationOutcome outcome;
    private final String discrepancyReason;

    public PaymentVerificationSecurityException(PaymentVerificationOutcome outcome, String discrepancyReason) {
        super("Payment signature verification failed: " + outcome + " - " + discrepancyReason);
        this.outcome = outcome;
        this.discrepancyReason = discrepancyReason;
    }

    public PaymentVerificationSecurityException(String message) {
        super(message);
        this.outcome = PaymentVerificationOutcome.INVALID_SIGNATURE;
        this.discrepancyReason = message;
    }
}
