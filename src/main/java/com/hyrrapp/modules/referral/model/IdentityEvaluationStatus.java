package com.hyrrapp.modules.referral.model;

/**
 * High-level status of the referral identity evaluation lifecycle.
 */
public enum IdentityEvaluationStatus {
    /**
     * Evaluation completed successfully with definitive relationship classifications.
     */
    COMPLETED,

    /**
     * Essential participant data is missing (e.g. candidate has not registered or lacks profile info).
     */
    INSUFFICIENT_DATA,

    /**
     * Evaluation encountered an unhandled infrastructure or lookup error.
     */
    FAILED
}

