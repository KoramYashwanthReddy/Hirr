package com.hyrrapp.modules.resumeintelligence.skills.enums;

/**
 * Type of term flagged for administrative taxonomy review.
 */
public enum SkillReviewType {
    UNRECOGNIZED("Unrecognized Term", "Extracted term not present in the canonical skill taxonomy or aliases"),
    AMBIGUOUS("Ambiguous Match", "Extracted term matched multiple candidate skills and requires human disambiguation");

    private final String displayName;
    private final String description;

    SkillReviewType(String displayName, String description) {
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

