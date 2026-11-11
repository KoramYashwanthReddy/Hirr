package com.hyrrapp.modules.referral.model;

/**
 * The event or technical entrypoint through which first-touch attribution was established or confirmed.
 */
public enum AttributionSource {
    /**
     * Established via visitor clicking a public referral link.
     */
    REFERRAL_LINK_CLICK,

    /**
     * Established upon candidate registration with a referral token context.
     */
    CANDIDATE_REGISTRATION,

    /**
     * Established upon candidate job application submission with a referral token.
     */
    APPLICATION_SUBMISSION,

    /**
     * Established or corrected via an authorized administrative workflow.
     */
    MANUAL_CORRECTION
}

