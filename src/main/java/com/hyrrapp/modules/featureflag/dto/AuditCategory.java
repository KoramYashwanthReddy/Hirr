package com.hyrrapp.modules.featureflag.dto;

public enum AuditCategory {
    CONFIGURATION,
    SECURITY,
    LIFECYCLE,
    INTEGRITY,
    OPERATIONAL;

    public static AuditCategory fromString(String value) {
        if (value == null || value.isBlank()) return CONFIGURATION;
        try {
            return AuditCategory.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return CONFIGURATION;
        }
    }
}
