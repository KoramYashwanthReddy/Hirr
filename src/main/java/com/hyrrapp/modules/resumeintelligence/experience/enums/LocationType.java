package com.hyrrapp.modules.resumeintelligence.experience.enums;

public enum LocationType {
    ON_SITE("On-site"),
    REMOTE("Remote"),
    HYBRID("Hybrid"),
    UNSPECIFIED("Unspecified");

    private final String displayName;

    LocationType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}

