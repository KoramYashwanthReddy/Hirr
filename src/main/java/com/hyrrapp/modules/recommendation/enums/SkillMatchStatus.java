package com.hyrrapp.modules.recommendation.enums;

/**
 * Skill requirement overlap classification between a candidate profile and a target job.
 */
public enum SkillMatchStatus {
    /**
     * 75% or greater skill coverage.
     */
    HIGH_MATCH,

    /**
     * 50% to 74% skill coverage.
     */
    MODERATE_MATCH,

    /**
     * Under 50% skill coverage.
     */
    LOW_MATCH,

    /**
     * Neither candidate nor job has structured skill metadata available.
     */
    INSUFFICIENT_DATA
}
