package com.hyrrapp.modules.referral.model;

/**
 * Canonical identity relationship classifications for Module 20:
 * Self-Referral Detection & Identity Relationship Validation.
 */
public enum IdentityRelationshipType {
    /**
     * Direct self-referral where the referrer user ID matches the candidate user ID.
     */
    SAME_VERIFIED_ACCOUNT,

    /**
     * Referrer verified email matches the candidate verified user email or authoritative email.
     */
    SAME_VERIFIED_EMAIL,

    /**
     * Referrer verified phone matches the candidate verified phone number.
     */
    SAME_VERIFIED_PHONE,

    /**
     * Both accounts share a verified external identity provider mapping or corporate SSO ID.
     */
    SAME_VERIFIED_EXTERNAL_IDENTITY,

    /**
     * Potential overlap on self-reported, unverified profile attributes or secondary contact info.
     */
    POTENTIAL_IDENTITY_OVERLAP,

    /**
     * Candidate has not registered an account or required verified identity information is unavailable.
     */
    INSUFFICIENT_IDENTITY_EVIDENCE,

    /**
     * Evaluated across all supported authoritative sources and no identity overlap was detected.
     */
    NO_SUPPORTED_MATCH,

    /**
     * Evaluation encountered a technical failure or corrupted state.
     */
    EVALUATION_FAILED
}

