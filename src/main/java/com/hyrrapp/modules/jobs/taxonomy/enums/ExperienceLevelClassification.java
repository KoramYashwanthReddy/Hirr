package com.hyrrapp.modules.jobs.taxonomy.enums;

import lombok.Getter;

@Getter
public enum ExperienceLevelClassification {
    ENTRY_LEVEL("Entry-level", 0, 2, "0 - 2 years of professional experience"),
    MID_LEVEL("Mid-level", 3, 5, "3 - 5 years of professional experience"),
    SENIOR_LEVEL("Senior", 5, 8, "5 - 8 years of professional experience"),
    LEAD_STAFF("Lead / Staff", 8, 12, "8 - 12 years of specialized leadership experience"),
    EXECUTIVE("Executive / Director", 12, 35, "12+ years of organizational leadership experience");

    private final String displayName;
    private final int minYears;
    private final int maxYears;
    private final String description;

    ExperienceLevelClassification(String displayName, int minYears, int maxYears, String description) {
        this.displayName = displayName;
        this.minYears = minYears;
        this.maxYears = maxYears;
        this.description = description;
    }

    public static ExperienceLevelClassification fromString(String text) {
        if (text == null || text.isBlank()) {
            return MID_LEVEL;
        }
        String clean = text.trim().toUpperCase().replace("-", "_").replace(" ", "_").replace("/", "_");
        for (ExperienceLevelClassification c : values()) {
            if (c.name().equalsIgnoreCase(clean) || c.displayName.equalsIgnoreCase(text.trim())) {
                return c;
            }
        }
        if (clean.contains("ENTRY") || clean.contains("JUNIOR")) return ENTRY_LEVEL;
        if (clean.contains("MID")) return MID_LEVEL;
        if (clean.contains("SENIOR")) return SENIOR_LEVEL;
        if (clean.contains("LEAD") || clean.contains("STAFF") || clean.contains("PRINCIPAL")) return LEAD_STAFF;
        if (clean.contains("EXEC") || clean.contains("DIRECTOR") || clean.contains("VP")) return EXECUTIVE;
        return null;
    }
}
