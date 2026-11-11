package com.hyrrapp.modules.referral.distribution.enums;

public enum PolicyType {
    COMMISSION,
    SERVICE_FEE;

    public static PolicyType fromString(String value) {
        if (value == null) return null;
        for (PolicyType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        return null;
    }
}

