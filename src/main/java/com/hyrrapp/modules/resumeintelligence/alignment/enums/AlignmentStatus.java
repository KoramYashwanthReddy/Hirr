package com.hyrrapp.modules.resumeintelligence.alignment.enums;

/**
 * Module 22: Deterministic alignment status for resume-to-job requirements.
 * Adheres to transparent, non-punitive phrasing: unstated requirements are treated
 * as "not demonstrated in the available resume information" rather than lack of competence.
 */
public enum AlignmentStatus {
    /**
     * Requirement is directly evidenced in the selected resume or confirmed candidate profile.
     */
    DEMONSTRATED,

    /**
     * Requirement is partially evidenced or adjacent within the technical skill taxonomy.
     */
    PARTIALLY_DEMONSTRATED,

    /**
     * Requirement was not found in the selected resume or profile.
     * Stated as: "Not demonstrated in the available resume information".
     */
    NOT_DEMONSTRATED,

    /**
     * Partial mention or ambiguous extraction with confidence below threshold.
     */
    INSUFFICIENT_EVIDENCE,

    /**
     * Job requirement could not be deterministically normalized to the canonical taxonomy.
     */
    UNRESOLVED
}

