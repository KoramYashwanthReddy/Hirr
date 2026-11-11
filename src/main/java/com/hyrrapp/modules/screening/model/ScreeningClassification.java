package com.hyrrapp.modules.screening.model;

/**
 * Overall screening classification outcome (Module 22).
 * These are explainable screening classifications, not final fraud determinations.
 */
public enum ScreeningClassification {
    CLEAR,
    REVIEW_RECOMMENDED,
    ELEVATED_CONCERN,
    INCONCLUSIVE
}

