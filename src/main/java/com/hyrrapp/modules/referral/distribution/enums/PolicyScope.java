package com.hyrrapp.modules.referral.distribution.enums;

public enum PolicyScope {
    PLATFORM_DEFAULT,
    COMPANY_OVERRIDE,
    CAMPAIGN_OVERRIDE;

    public static PolicyScope fromString(String value) {
        if (value == null) return null;
        for (PolicyScope scope : values()) {
            if (scope.name().equalsIgnoreCase(value.trim())) {
                return scope;
            }
        }
        return null;
    }
}

