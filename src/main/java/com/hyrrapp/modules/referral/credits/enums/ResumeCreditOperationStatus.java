package com.hyrrapp.modules.referral.credits.enums;

/**
 * Execution lifecycle status of a logical resume intelligence or profile enrichment operation (Module 68).
 */
public enum ResumeCreditOperationStatus {
    INITIATED,
    ELIGIBILITY_VALIDATED,
    PROCESSING,
    COMPLETED,
    FAILED,
    CANCELLED,
    RECONCILIATION_REQUIRED
}

