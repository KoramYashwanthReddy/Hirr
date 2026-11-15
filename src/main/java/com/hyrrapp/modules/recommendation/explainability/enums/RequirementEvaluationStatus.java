package com.hyrrapp.modules.recommendation.explainability.enums;

/**
 * Deterministic status for individual requirement evaluations in Module 18.
 * Avoids false negatives by explicitly distinguishing unstated/unknown data from confirmed non-matches.
 */
public enum RequirementEvaluationStatus {
    MATCHED,
    PARTIALLY_MATCHED,
    NOT_DEMONSTRATED,
    UNMET,
    UNKNOWN,
    UNVERIFIED,
    NOT_APPLICABLE
}

