package com.hyrrapp.search.eligibility;

/**
 * High-level eligibility decision outcome (Module 67).
 * <p>
 * An eligibility result is an assessment against configured job criteria and must
 * not be presented as an automated hiring decision.
 */
public enum EligibilityStatus {
    /**
     * All mandatory eligibility criteria (experience, education, certifications, work mode) are satisfied.
     */
    ELIGIBLE,

    /**
     * Mandatory criteria are met, but some certifications are unverified or preferred criteria are missing.
     */
    POTENTIALLY_ELIGIBLE,

    /**
     * One or more mandatory criteria are explicitly not satisfied (e.g. insufficient experience, missing required degree).
     */
    INELIGIBLE,

    /**
     * Essential information required to assess mandatory criteria is missing from the candidate profile.
     */
    INSUFFICIENT_INFORMATION,

    /**
     * Criteria could not be evaluated reliably, or the job has no configured eligibility rules.
     */
    NOT_EVALUATED
}

