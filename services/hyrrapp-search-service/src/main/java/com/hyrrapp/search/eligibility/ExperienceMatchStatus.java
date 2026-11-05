package com.hyrrapp.search.eligibility;

/**
 * Granular experience matching result against job baseline requirements (Module 67).
 */
public enum ExperienceMatchStatus {
    /**
     * Candidate's verified experience meets or satisfies the required threshold.
     */
    MET,

    /**
     * Candidate's experience substantially exceeds the requirement (e.g. >= 2 years above minimum).
     */
    EXCEEDS,

    /**
     * Candidate's recorded experience falls below the required minimum threshold.
     */
    BELOW,

    /**
     * Candidate profile lacks sufficient employment history dates to compute experience reliably.
     */
    INSUFFICIENT_INFORMATION,

    /**
     * The job requisition did not specify an experience requirement for this dimension.
     */
    NOT_SPECIFIED
}

