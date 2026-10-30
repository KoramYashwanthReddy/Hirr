package com.hyrrapp.modules.recruitment.enums;

/**
 * Controlled verification states for candidate qualification, education, and assessment evidence.
 * An uploaded document is never automatically verified.
 */
public enum DocumentVerificationStatus {
    UNVERIFIED,
    PENDING_REVIEW,
    VERIFIED,
    REJECTED
}

