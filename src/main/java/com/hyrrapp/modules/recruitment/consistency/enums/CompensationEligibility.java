package com.hyrrapp.modules.recruitment.consistency.enums;

/**
 * Result of evaluating whether a proposed business compensation action is authorized (Module 31).
 */
public enum CompensationEligibility {
    /** Compensation is permitted and authorized by established business rules */
    PERMITTED,

    /** Compensation is strictly forbidden by policy (e.g. reversing a final confirmed hire) */
    FORBIDDEN_POLICY,

    /** Action cannot be performed automatically; requires explicit legal/HR approval */
    REQUIRES_MANUAL_INTERVENTION
}

