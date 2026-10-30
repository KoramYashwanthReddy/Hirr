package com.hyrrapp.modules.billing.catalog;

public enum FeatureClassification {
    SUBSCRIPTION_CONTROLLED,
    MANDATORY_PLATFORM,
    SECURITY_CRITICAL,
    COMPLIANCE_CRITICAL,
    INTERNAL_ADMINISTRATIVE,
    DEPRECATED,
    PREMIUM,
    ENTERPRISE,
    STANDARD,
    BASIC,
    PRO,
    CORE,
    ADD_ON,
    OPTIONAL;

    public static FeatureClassification fromString(String value) {
        if (value == null || value.isBlank()) {
            return SUBSCRIPTION_CONTROLLED;
        }
        String normalized = value.trim().toUpperCase();
        for (FeatureClassification fc : values()) {
            if (fc.name().equals(normalized)) {
                return fc;
            }
        }
        return SUBSCRIPTION_CONTROLLED;
    }
}


