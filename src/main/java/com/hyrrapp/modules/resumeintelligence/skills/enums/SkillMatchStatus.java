package com.hyrrapp.modules.resumeintelligence.skills.enums;

/**
 * High-level verification status of a skill match.
 */
public enum SkillMatchStatus {
    CONFIRMED("Confirmed", "Deterministically verified against canonical name or approved alias"),
    PROVISIONAL("Provisional", "Rule-normalized match pending optional user verification"),
    AMBIGUOUS("Ambiguous", "Requires human review to disambiguate among candidate canonical skills"),
    UNRECOGNIZED("Unrecognized", "Unknown term preserved for administrative review without polluting the taxonomy");

    private final String displayName;
    private final String description;

    SkillMatchStatus(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}

