package com.hyrrapp.modules.resumeintelligence.skills.enums;

/**
 * Deterministic method used to resolve an extracted skill term against the enterprise taxonomy.
 */
public enum SkillMatchMethod {
    EXACT_CANONICAL("Exact Canonical Match", "Exact string or case-insensitive match against a canonical skill name"),
    EXACT_ALIAS("Exact Alias Match", "Exact match against an approved alias or synonym in the taxonomy"),
    NORMALIZED_RULE("Normalized Rule Match", "Match resolved via punctuation, spacing, or version-normalization rule"),
    AMBIGUOUS("Ambiguous Match", "Multiple candidate taxonomy skills matched without deterministic disambiguation"),
    UNRECOGNIZED("Unrecognized Term", "Term extracted from resume content with no matching taxonomy entry");

    private final String displayName;
    private final String description;

    SkillMatchMethod(String displayName, String description) {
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

