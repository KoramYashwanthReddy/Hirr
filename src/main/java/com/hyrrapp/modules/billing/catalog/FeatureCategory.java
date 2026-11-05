package com.hyrrapp.modules.billing.catalog;

public enum FeatureCategory {
    // Canonical Recruitment Categories (Module 27)
    APPLICATION_MANAGEMENT,
    SCREENING,
    INTERVIEWS,
    EVALUATIONS,
    HIRING_DECISIONS,
    OFFERS,
    COMMUNICATIONS,
    RECRUITMENT_ANALYTICS,

    // Platform & Workspace Categories
    CANDIDATE_SERVICES,
    RECRUITER_WORKSPACE,
    TALENT_SOURCING,
    INTERVIEW_CALIBRATION,
    ANALYTICS_REPORTING,
    INTEGRATIONS_API,
    CORE_PLATFORM,
    GENERAL,
    RECRUITMENT,
    OTHER;

    public static FeatureCategory fromString(String value) {
        if (value == null || value.isBlank()) {
            return CORE_PLATFORM;
        }
        String normalized = value.trim().toUpperCase().replace(" ", "_").replace("-", "_");
        for (FeatureCategory fc : values()) {
            if (fc.name().equals(normalized)) {
                return fc;
            }
        }
        return CORE_PLATFORM;
    }
}
