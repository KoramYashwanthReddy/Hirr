package com.hyrrapp.modules.referral.credits.enums;

/**
 * Outcomes of referral reward credit eligibility evaluation (Module 62 Section 4).
 */
public enum CreditAwardEligibilityStatus {
    ELIGIBLE,
    PENDING_QUALIFICATION,
    PENDING_APPROVAL,
    INELIGIBLE,
    REJECTED,
    ALREADY_ISSUED,
    TEMPORARILY_BLOCKED,
    REQUIRES_INVESTIGATION
}

