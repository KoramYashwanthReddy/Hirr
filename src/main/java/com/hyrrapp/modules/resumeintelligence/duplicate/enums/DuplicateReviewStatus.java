package com.hyrrapp.modules.resumeintelligence.duplicate.enums;

/**
 * Lifecycle state of a duplicate investigation case in the review workflow.
 */
public enum DuplicateReviewStatus {
    /**
     * Awaiting review by authorized recruiter or administrator.
     */
    PENDING_REVIEW,

    /**
     * Algorithmic evaluation flagged potential duplicate records.
     */
    POTENTIAL_DUPLICATE,

    /**
     * Reviewed and verified as not a duplicate.
     */
    NOT_DUPLICATE,

    /**
     * Confirmed as a duplicate by an authorized reviewer.
     */
    CONFIRMED_DUPLICATE,

    /**
     * Reviewed and dismissed as two distinct individuals / documents (not a duplicate).
     */
    RESOLVED_NOT_DUPLICATE,

    /**
     * Insufficient evidence to establish duplicate status.
     */
    INSUFFICIENT_EVIDENCE,

    /**
     * Ambiguous or conflicting signals require manual human review.
     */
    REVIEW_REQUIRED,

    /**
     * Review deferred for further verification or candidate contact.
     */
    DEFERRED,

    /**
     * The candidate accounts have been safely reconciled.
     */
    RECONCILED
}

