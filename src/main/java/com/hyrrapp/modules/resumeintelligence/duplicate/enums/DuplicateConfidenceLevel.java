package com.hyrrapp.modules.resumeintelligence.duplicate.enums;

/**
 * Transparent confidence classification supported by verified evidence.
 */
public enum DuplicateConfidenceLevel {
    /**
     * Cryptographic proof or 100% identical data.
     */
    EXACT_MATCH,

    /**
     * Strong deterministic identity match (verified email or phone + matching name).
     */
    STRONG_DUPLICATE,

    /**
     * Probable match requiring reviewer inspection (similar extracted text, matching unverified contact).
     */
    POSSIBLE_DUPLICATE,

    /**
     * Ambiguous or conflicting signals requiring human review before action.
     */
    UNCERTAIN_REVIEW_REQUIRED,

    /**
     * Insufficient evidence to suggest a duplicate relationship.
     */
    INSUFFICIENT_EVIDENCE
}

