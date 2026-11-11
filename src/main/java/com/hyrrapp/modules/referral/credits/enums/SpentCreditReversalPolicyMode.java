package com.hyrrapp.modules.referral.credits.enums;

/**
 * Explicit policy modes when reversing an award whose credits have already been partially or fully spent (Module 71).
 */
public enum SpentCreditReversalPolicyMode {
    /**
     * Only reverses remaining unspent (pending or available) credits; does not create a deficit or negative balance.
     */
    REVERSE_UNSPENT_ONLY,

    /**
     * Reverses available balance to zero and records the unrecovered spent portion in
     * wallet.unrecoveredRedeemedCredits with wallet.recoveryRestrictionActive = true.
     */
    ALLOW_DEFICIT_WITH_RESTRICTION,

    /**
     * Holds the request in MANUAL_REVIEW_REQUIRED whenever the target award has already been partially or fully spent.
     */
    MANUAL_REVIEW_REQUIRED
}

