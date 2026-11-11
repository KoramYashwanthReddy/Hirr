package com.hyrrapp.modules.referral.model;

/**
 * Match confidence classification for an identity finding.
 */
public enum IdentityMatchConfidence {
    /**
     * Absolute confirmed identity match (e.g., direct user account ID equality).
     */
    CONFIRMED,

    /**
     * High confidence verified match (e.g., verified email or verified phone collision).
     */
    HIGH,

    /**
     * Medium confidence overlap on unverified or secondary attributes.
     */
    MEDIUM,

    /**
     * Low confidence match.
     */
    LOW,

    /**
     * No match detected.
     */
    NONE
}

