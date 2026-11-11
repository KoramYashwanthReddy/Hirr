package com.hyrrapp.modules.referral.outcome.model;

/**
 * Distinguishable outcome categories across candidate, employer, verification,
 * and post-joining employment lifecycle events (Module 35).
 */
public enum OutcomeCategory {
    CANDIDATE_WITHDREW,
    RECRUITER_REJECTED,
    HIRING_MANAGER_REJECTED,
    OFFER_DECLINED,
    OFFER_WITHDRAWN,
    INTERVIEW_CANCELLED,
    INTERVIEW_NO_SHOW,
    JOB_CANCELLED,
    JOINING_CANCELLED,
    EMPLOYMENT_EARLY_TERMINATION,
    OUTCOME_CORRECTION
}

