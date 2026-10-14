package com.hyrrapp.modules.featureflag.entity;

public enum FeatureFlagStatus {
    ACTIVE,
    DISABLED,
    ARCHIVED;

    public static FeatureFlagStatus fromString(String val) {
        if (val == null) return DISABLED;
        String normalized = val.trim().toUpperCase();
        if (normalized.equals("ENABLED") || normalized.equals("ACTIVE")) {
            return ACTIVE;
        }
        if (normalized.equals("DISABLED") || normalized.equals("INACTIVE")) {
            return DISABLED;
        }
        if (normalized.equals("ARCHIVED")) {
            return ARCHIVED;
        }
        return FeatureFlagStatus.valueOf(normalized);
    }
}
