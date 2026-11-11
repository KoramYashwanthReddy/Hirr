package com.hyrrapp.modules.referral.model;

/**
 * Lifecycle status of an established first-touch referral attribution.
 */
public enum AttributionStatus {
    /**
     * Initial referral link interaction captured before candidate identity is verified or registered.
     */
    PENDING_IDENTITY,

    /**
     * Authoritative first-touch attribution associated with an identified candidate.
     */
    ATTRIBUTED,

    /**
     * Referral determined to be ineligible (e.g., self-referral, outside eligible policy).
     */
    INELIGIBLE,

    /**
     * Attribution window elapsed before candidate applied to the job/campaign.
     */
    EXPIRED,

    /**
     * Explicitly invalidated by an authorized administrative action.
     */
    INVALIDATED
}

