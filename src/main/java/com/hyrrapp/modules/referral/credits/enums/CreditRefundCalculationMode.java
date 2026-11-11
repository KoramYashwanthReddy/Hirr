package com.hyrrapp.modules.referral.credits.enums;

/**
 * Policy-driven calculation modes for credit refunds, cancellations, and reversals (Module 71).
 */
public enum CreditRefundCalculationMode {
    FULL_REFUND,
    PRORATED_UNUSED,
    FIXED_PERCENTAGE,
    UNSPENT_ONLY,
    NO_REFUND
}

