package com.hyrrapp.search.eligibility;

/**
 * Certification evaluation outcome against job criteria (Module 67).
 */
public enum CertificationMatchStatus {
    /**
     * Active, unexpired certification issued by recognized authority with verified credential status.
     */
    VERIFIED_MATCH,

    /**
     * Candidate lists the certification with matching name/issuing organization, but credential is unverified.
     */
    MATCH_UNVERIFIED,

    /**
     * Candidate possessed the certification, but the recorded expiration date has passed.
     */
    EXPIRED,

    /**
     * Required certification is missing from the candidate's profile.
     */
    MISSING,

    /**
     * Certification was preferred or optional and candidate does not possess it.
     */
    NOT_REQUIRED,

    /**
     * Requisition does not require any professional certifications.
     */
    NOT_EVALUATED
}

