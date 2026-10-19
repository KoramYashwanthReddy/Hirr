package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when a coupon fails eligibility or policy validation (e.g., expired, inactive,
 * plan restriction, minimum amount not met, audience mismatch).
 */
public class CouponValidationException extends RuntimeException {
    public CouponValidationException(String message) {
        super(message);
    }
}
