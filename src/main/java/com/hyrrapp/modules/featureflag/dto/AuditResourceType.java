package com.hyrrapp.modules.featureflag.dto;

public enum AuditResourceType {
    FEATURE_FLAG,
    ENVIRONMENT,
    TARGETING_RULE,
    ROLLOUT,
    SCHEDULE,
    COMPANY_OVERRIDE,
    DEPENDENCY,
    ANALYTICS,
    SECURITY_EVENT,
    AUDIT_SYSTEM;

    public static AuditResourceType fromString(String value) {
        if (value == null || value.isBlank()) return FEATURE_FLAG;
        try {
            return AuditResourceType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return FEATURE_FLAG;
        }
    }
}
