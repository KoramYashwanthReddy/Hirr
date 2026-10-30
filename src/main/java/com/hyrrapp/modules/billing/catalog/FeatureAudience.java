package com.hyrrapp.modules.billing.catalog;

public enum FeatureAudience {
    INDIVIDUAL_USER,
    COMPANY,
    ALL,
    USER,
    CANDIDATE,
    EMPLOYER;

    public static FeatureAudience fromString(String value) {
        if (value == null || value.isBlank()) {
            return ALL;
        }
        String normalized = value.trim().toUpperCase();
        if ("USER".equals(normalized) || "CANDIDATE".equals(normalized) || "INDIVIDUAL".equals(normalized)) {
            return INDIVIDUAL_USER;
        }
        if ("EMPLOYER".equals(normalized) || "ORGANIZATION".equals(normalized)) {
            return COMPANY;
        }
        for (FeatureAudience fa : values()) {
            if (fa.name().equals(normalized)) {
                return fa;
            }
        }
        return ALL;
    }
}


