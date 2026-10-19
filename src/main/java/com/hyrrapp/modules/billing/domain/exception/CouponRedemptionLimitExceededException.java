package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when a coupon has reached its global redemption cap or the per-customer
 * redemption allowance has been exceeded.
 */
public class CouponRedemptionLimitExceededException extends RuntimeException {
    public CouponRedemptionLimitExceededException(String message) {
        super(message);
    }
}
