package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when a coupon code or ID does not exist in the platform catalog.
 */
public class CouponNotFoundException extends RuntimeException {
    public CouponNotFoundException(String message) {
        super(message);
    }
}
