package com.hyrrapp.search.eligibility;

/**
 * Educational qualification evaluation outcome (Module 67).
 */
public enum QualificationMatchStatus {
    /**
     * Candidate possesses a degree or qualification that fully meets or exceeds requirements.
     */
    QUALIFICATION_MET,

    /**
     * Candidate's highest completed qualification is below the required degree level or in a non-qualifying field.
     */
    QUALIFICATION_NOT_MET,

    /**
     * Candidate degree level matches or is related, but field of study or completion status is partial.
     */
    QUALIFICATION_PARTIAL,

    /**
     * Degree is stated on candidate profile but lacks external or documentary verification where required.
     */
    QUALIFICATION_UNVERIFIED,

    /**
     * Candidate profile contains no educational background records.
     */
    QUALIFICATION_NOT_PROVIDED,

    /**
     * The job requisition does not specify any educational requirement.
     */
    NOT_EVALUATED
}

