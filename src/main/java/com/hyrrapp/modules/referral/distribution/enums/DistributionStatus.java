package com.hyrrapp.modules.referral.distribution.enums;

public enum DistributionStatus {
    CALCULATED,
    RESERVED,
    FAILED;

    public static DistributionStatus fromString(String value) {
        if (value == null) return null;
        for (DistributionStatus status : values()) {
            if (status.name().equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        return null;
    }
}

