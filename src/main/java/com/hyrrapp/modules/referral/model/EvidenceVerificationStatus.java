package com.hyrrapp.modules.referral.model;

/**
 * Verification state of an identity evidence attribute.
 */
public enum EvidenceVerificationStatus {
    /**
     * Attribute is authoritatively verified (e.g., verified email, 2FA-verified phone, authenticated account).
     */
    VERIFIED,

    /**
     * Attribute was entered in a self-reported profile or form without cryptographic or OTP verification.
     */
    UNVERIFIED,

    /**
     * Multiple conflicting verification records exist.
     */
    INCONCLUSIVE,

    /**
     * Evidence cannot be retrieved because the candidate account does not exist or attribute is missing.
     */
    UNAVAILABLE
}

