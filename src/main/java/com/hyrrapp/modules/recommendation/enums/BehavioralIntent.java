package com.hyrrapp.modules.recommendation.enums;

/**
 * High-level behavioral intent classification of a user derived deterministically
 * from validated engagement activity, explicit preferences, and interaction recency.
 * 
 * Used for explainable personalization without inferring sensitive or protected characteristics.
 */
public enum BehavioralIntent {
    /**
     * User is actively applying, saving jobs, and viewing postings with high frequency.
     */
    ACTIVELY_JOB_SEEKING,

    /**
     * User explores across multiple categories or job roles with moderate viewing.
     */
    EXPLORING_OPPORTUNITIES,

    /**
     * User engages with career growth, leadership, and promotional recommendation pathways.
     */
    CAREER_GROWTH,

    /**
     * User focuses on skill recommendations, learning opportunities, and technical upskilling.
     */
    SKILL_DEVELOPMENT,

    /**
     * User researches employers, follows corporate brands, and explores organizations.
     */
    COMPANY_EXPLORATION,

    /**
     * User discovers peer professionals, recruiters, and network connections.
     */
    PROFESSIONAL_DISCOVERY,

    /**
     * User has an established profile or historical records, but zero interactions in the last 30 days.
     */
    LOW_RECENT_ACTIVITY,

    /**
     * User has minimal or zero profile preferences and insufficient behavioral history.
     */
    INSUFFICIENT_DATA
}
