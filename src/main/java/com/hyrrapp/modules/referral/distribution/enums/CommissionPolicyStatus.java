package com.hyrrapp.modules.referral.distribution.enums;

public enum CommissionPolicyStatus {
    DRAFT,
    ACTIVE,
    RETIRED;

    public static CommissionPolicyStatus fromString(String value) {
        if (value == null) return null;
        for (CommissionPolicyStatus status : values()) {
            if (status.name().equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        return null;
    }
}

