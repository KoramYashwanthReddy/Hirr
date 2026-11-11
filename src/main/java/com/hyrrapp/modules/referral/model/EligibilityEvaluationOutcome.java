package com.hyrrapp.modules.referral.model;

/**
 * Outcome of evaluating a referral against a configured bounty rule (Module 12).
 */
public enum EligibilityEvaluationOutcome {
    ELIGIBLE,
    NOT_ELIGIBLE,
    PENDING,
    INVALID_CONFIGURATION
}

