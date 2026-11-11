package com.hyrrapp.modules.referral.model;

/**
 * Detection method used to evaluate identity relationship between participants.
 */
public enum IdentityDetectionMethod {
    /**
     * Exact match between referrer user identifier and candidate user identifier.
     */
    DIRECT_ACCOUNT_MATCH,

    /**
     * Normalized comparison of verified email addresses.
     */
    VERIFIED_EMAIL_MATCH,

    /**
     * Normalized comparison of verified phone numbers.
     */
    VERIFIED_PHONE_MATCH,

    /**
     * Verified external identity or SSO identity matching.
     */
    EXTERNAL_IDENTITY_MATCH,

    /**
     * Unverified contact or profile attribute overlap.
     */
    UNVERIFIED_ATTRIBUTE_OVERLAP,

    /**
     * Clean evaluation where all supported sources confirmed non-overlap.
     */
    HEURISTIC_EXCLUSION
}

