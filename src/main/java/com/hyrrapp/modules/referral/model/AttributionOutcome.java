package com.hyrrapp.modules.referral.model;

/**
 * The evaluation outcome when attempting to establish or associate referral attribution.
 */
public enum AttributionOutcome {
    /**
     * A new authoritative first-touch attribution was persisted for the candidate in this scope.
     */
    NEWLY_ESTABLISHED,

    /**
     * A valid earlier attribution already existed with the same referrer; existing record preserved.
     */
    EXISTING_PRESERVED,

    /**
     * A competing attribution from another referrer already exists for this candidate/scope.
     * The first-touch invariant is enforced and the original referrer is preserved without overwrite.
     */
    CONFLICT_DETECTED,

    /**
     * The referral attempt was rejected due to policy violations (e.g., self-referral, expired link, revoked token).
     */
    INELIGIBLE_REJECTED
}

