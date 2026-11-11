package com.hyrrapp.modules.referral.hiring.model;

/**
 * Authoritative hiring outcome verification states for Module 34.
 */
public enum HiringVerificationStatus {
    NOT_REQUIRED,
    PENDING_VERIFICATION,
    EVIDENCE_REQUIRED,
    UNDER_REVIEW,
    VERIFIED,
    REJECTED,
    REQUIRES_ADDITIONAL_EVIDENCE,
    SUPERSEDED
}

