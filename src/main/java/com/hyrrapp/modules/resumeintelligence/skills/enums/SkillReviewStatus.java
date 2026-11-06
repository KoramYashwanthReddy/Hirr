package com.hyrrapp.modules.resumeintelligence.skills.enums;

/**
 * Triage status for an ambiguous or unrecognized skill review item.
 */
public enum SkillReviewStatus {
    PENDING("Pending Review", "Awaiting administrator decision"),
    APPROVED_AS_NEW_SKILL("Approved as New Skill", "Promoted to a new canonical skill record"),
    MAPPED_AS_ALIAS("Mapped as Alias", "Mapped as an approved alias to an existing canonical skill"),
    REJECTED("Rejected", "Rejected as not a relevant or legitimate professional skill");

    private final String displayName;
    private final String description;

    SkillReviewStatus(String displayName, String description) {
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

