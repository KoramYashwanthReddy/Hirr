package com.hyrrapp.modules.recommendation.enums;

/**
 * Standard interest dimensions evaluated across explicit preferences and behavioral interactions.
 */
public enum InterestDimension {
    /**
     * Professional domain or functional discipline (e.g. Software Engineering, Marketing).
     */
    JOB_CATEGORY,

    /**
     * Technical, domain, or soft skills (e.g. Java, Spring Boot, React, SQL).
     */
    SKILL,

    /**
     * Normalized target job titles (e.g. Senior Backend Engineer, Product Manager).
     */
    JOB_TITLE,

    /**
     * Industry sector (e.g. Fintech, Healthcare, E-Commerce).
     */
    INDUSTRY,

    /**
     * Geographical target (e.g. San Francisco, London, Berlin).
     */
    LOCATION,

    /**
     * Work mode arrangement (e.g. Remote, Hybrid, On-site).
     */
    WORK_MODE,

    /**
     * Employment terms (e.g. Full-time, Contract, Part-time).
     */
    EMPLOYMENT_TYPE,

    /**
     * Preferred or followed employers and companies.
     */
    COMPANY,

    /**
     * Recommendation module category affinity (e.g. JOBS, COMPANIES, PEOPLE).
     */
    RECOMMENDATION_CATEGORY
}
