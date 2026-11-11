package com.hyrrapp.modules.duplicate.model;

/**
 * Categorization of matching relationships identified between records (Module 21).
 */
public enum DuplicateMatchCategory {
    /**
     * Source and target share the exact authoritative user/candidate account identifier.
     */
    EXACT_ACCOUNT_MATCH,

    /**
     * Source and target share a verified primary contact attribute (verified email or verified phone).
     */
    VERIFIED_CONTACT_MATCH,

    /**
     * Active concurrent application duplicate for the same job posting while status is active.
     */
    ACTIVE_APPLICATION_DUPLICATE,

    /**
     * Cryptographically identical SHA-256 normalized resume text fingerprint.
     */
    EXACT_RESUME_FINGERPRINT,

    /**
     * High token-level or n-gram similarity above configured threshold (deterministic Jaccard).
     */
    HIGH_RESUME_SIMILARITY,

    /**
     * Secondary signal overlap (e.g. self-reported unverified phone or normalized name match).
     */
    UNVERIFIED_PROFILE_OVERLAP,

    /**
     * Cross-reference match through referral or application submission history.
     */
    CROSS_REFERENCE_MATCH
}

