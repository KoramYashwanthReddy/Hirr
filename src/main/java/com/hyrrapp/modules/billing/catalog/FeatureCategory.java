package com.hyrrapp.modules.billing.catalog;

public enum FeatureCategory {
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
        String normalized = value.trim().toUpperCase();
        for (FeatureCategory fc : values()) {
            if (fc.name().equals(normalized)) {
                return fc;
            }
        }
        return CORE_PLATFORM;
    }
}


