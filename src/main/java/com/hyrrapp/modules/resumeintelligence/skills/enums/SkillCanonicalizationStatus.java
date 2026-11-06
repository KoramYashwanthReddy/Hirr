package com.hyrrapp.modules.resumeintelligence.skills.enums;

/**
 * Processing status of resume skill extraction and taxonomy canonicalization.
 */
public enum SkillCanonicalizationStatus {
    NOT_STARTED("Not Started", "Skill extraction and canonicalization has not been initiated"),
    IN_PROGRESS("In Progress", "Currently matching resume content against enterprise taxonomy"),
    COMPLETED("Completed", "Successfully extracted and canonicalized resume skills"),
    COMPLETED_WITH_WARNINGS("Completed with Warnings", "Extraction completed with ambiguous or unrecognized skills"),
    FAILED("Failed", "Skill canonicalization encountered an unrecoverable error");

    private final String displayName;
    private final String description;

    SkillCanonicalizationStatus(String displayName, String description) {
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

