package com.hyrrapp.modules.jobs.taxonomy.enums;

import lombok.Getter;

@Getter
public enum WorkplaceArrangementClassification {
    ON_SITE("On-site", "Requires physical attendance at primary office location"),
    HYBRID("Hybrid", "Split between office location and remote workspace"),
    REMOTE("Remote", "Fully remote; no primary office attendance required");

    private final String displayName;
    private final String description;

    WorkplaceArrangementClassification(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public static WorkplaceArrangementClassification fromString(String text) {
        if (text == null || text.isBlank()) {
            return ON_SITE;
        }
        String clean = text.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (WorkplaceArrangementClassification c : values()) {
            if (c.name().equalsIgnoreCase(clean) || c.displayName.equalsIgnoreCase(text.trim())) {
                return c;
            }
        }
        if ("ONSITE".equalsIgnoreCase(clean)) {
            return ON_SITE;
        }
        return null;
    }
}
