package com.hyrrapp.modules.referral.credits.enums;

/**
 * High-level user-facing transaction categories for presentation in transaction history and statements (Module 72).
 * Distinguishes business events (e.g. EARNING, MATURATION, RESERVATION_HOLD, CONSUMPTION, RELEASE, REFUND, REVERSAL, EXPIRATION, ADJUSTMENT).
 */
public enum CreditTransactionDisplayCategory {
    CREDIT_EARNED,
    CREDIT_MATURED,
    RESERVATION_HOLD,
    RESERVATION_RELEASE,
    CREDIT_SPENT,
    CREDIT_REFUNDED,
    CREDIT_REVERSED,
    CREDIT_EXPIRED,
    ADMINISTRATIVE_ADJUSTMENT,
    RECONCILIATION_CORRECTION;

    public static CreditTransactionDisplayCategory fromTransactionType(HirrCreditTransactionType type) {
        if (type == null) {
            return ADMINISTRATIVE_ADJUSTMENT;
        }
        return switch (type) {
            case REFERRAL_CREDIT_AWARD, PROMOTIONAL_CREDIT_AWARD -> CREDIT_EARNED;
            case CREDIT_MATURATION -> CREDIT_MATURED;
            case CREDIT_RESERVATION -> RESERVATION_HOLD;
            case RESERVATION_RELEASE -> RESERVATION_RELEASE;
            case CREDIT_CONSUMPTION -> CREDIT_SPENT;
            case REDEMPTION_REFUND -> CREDIT_REFUNDED;
            case REWARD_REVERSAL -> CREDIT_REVERSED;
            case CREDIT_EXPIRATION -> CREDIT_EXPIRED;
            case ADMINISTRATIVE_CREDIT_ADJUSTMENT -> ADMINISTRATIVE_ADJUSTMENT;
            case CORRECTION_TRANSACTION -> RECONCILIATION_CORRECTION;
        };
    }
}

