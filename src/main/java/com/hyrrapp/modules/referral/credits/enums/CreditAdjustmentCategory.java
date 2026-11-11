package com.hyrrapp.modules.referral.credits.enums;

/**
 * Authoritative credit adjustment and reversal semantic categories (Module 71 Section 4).
 * Keeps reservation release, consumed-credit refund, award reversal, cancellation adjustment,
 * expiration settlement, and administrative correction distinct.
 */
public enum CreditAdjustmentCategory {
    RESERVATION_RELEASE,
    CONSUMED_CREDIT_REFUND,
    AWARD_REVERSAL,
    CANCELLATION_ADJUSTMENT,
    EXPIRATION_SETTLEMENT,
    ADMINISTRATIVE_CORRECTION
}

