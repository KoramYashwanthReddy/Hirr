package com.hyrrapp.modules.referral.credits.enums;

/**
 * Six canonical cross-system reconciliation categories defined in Module 70 Section 10.
 */
public enum CreditReconciliationCategory {
    WALLET_AND_LEDGER,
    REWARD_AND_LEDGER,
    BUDGET_AND_ALLOCATION,
    RESERVATION_INCONSISTENCY,
    ENTITLEMENT_INCONSISTENCY,
    RESUME_PROCESSING_INCONSISTENCY,
    CAMPAIGN_AND_FEATURED_LISTING_INCONSISTENCY,
    STALE_OR_AMBIGUOUS_OPERATION,
    OUTBOX_AND_EVENT,
    REFUND_AND_REVERSAL,
    ADMINISTRATIVE_ADJUSTMENT
}

