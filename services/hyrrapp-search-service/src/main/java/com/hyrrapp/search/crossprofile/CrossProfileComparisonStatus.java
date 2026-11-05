package com.hyrrapp.search.crossprofile;

/**
 * Discrete comparison status for skills and competencies across multiple candidate profiles (Module 69).
 */
public enum CrossProfileComparisonStatus {

    /**
     * Skill is present in all or multiple selected candidate profiles.
     */
    SHARED,

    /**
     * Skill is present in only one individual candidate profile within the comparison cohort.
     */
    UNIQUE,

    /**
     * Non-shared skill that contributes complementary capabilities across different functional competencies.
     */
    COMPLEMENTARY,

    /**
     * Skill or competency required by a target (e.g. job requisition) but missing from candidate profile.
     */
    MISSING,

    /**
     * Skill or attribute was not recorded in candidate profile data.
     */
    NOT_RECORDED,

    /**
     * Skill was not recognized in the canonical skill taxonomy registry.
     */
    UNRECOGNIZED,

    /**
     * Skill or competency dimension was not evaluated for this comparison mode.
     */
    NOT_EVALUATED
}

