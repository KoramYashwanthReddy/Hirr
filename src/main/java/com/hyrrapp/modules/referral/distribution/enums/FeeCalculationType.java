package com.hyrrapp.modules.referral.distribution.enums;

public enum FeeCalculationType {
    PERCENTAGE,
    FIXED_AMOUNT,
    COMBINED;

    public static FeeCalculationType fromString(String value) {
        if (value == null) return null;
        for (FeeCalculationType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        return null;
    }
}

