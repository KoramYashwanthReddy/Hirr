package com.hyrrapp.modules.referral.distribution.enums;

public enum FeeBearingParty {
    DEDUCTED_FROM_GROSS,
    COMPANY_ADDITIONAL,
    PLATFORM_ABSORBED;

    public static FeeBearingParty fromString(String value) {
        if (value == null) return null;
        for (FeeBearingParty party : values()) {
            if (party.name().equalsIgnoreCase(value.trim())) {
                return party;
            }
        }
        return null;
    }
}

