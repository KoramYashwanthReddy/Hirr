package com.hyrrapp.modules.jobs.taxonomy.enums;

import lombok.Getter;

@Getter
public enum EducationLevelClassification {
    HIGH_SCHOOL("High School / Secondary", "High school diploma, GED, or secondary school completion"),
    ASSOCIATE("Associate Degree", "Two-year undergraduate associate degree or diploma"),
    BACHELOR("Bachelor's Degree", "Four-year undergraduate degree (B.Tech, B.S., B.A., etc.)"),
    MASTER("Master's Degree", "Postgraduate master's degree (M.Tech, M.S., MBA, M.A., etc.)"),
    DOCTORATE("Doctorate / Ph.D.", "Doctoral degree or professional doctorate"),
    NOT_SPECIFIED("Not Specified", "No formal degree prerequisite required");

    private final String displayName;
    private final String description;

    EducationLevelClassification(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public static EducationLevelClassification fromString(String text) {
        if (text == null || text.isBlank()) {
            return NOT_SPECIFIED;
        }
        String clean = text.trim().toUpperCase().replace("-", "_").replace(" ", "_").replace("'", "");
        for (EducationLevelClassification c : values()) {
            if (c.name().equalsIgnoreCase(clean) || c.displayName.equalsIgnoreCase(text.trim())) {
                return c;
            }
        }
        if (clean.contains("BACHELOR") || clean.contains("B.TECH") || clean.contains("B.S") || clean.contains("B.E")) return BACHELOR;
        if (clean.contains("MASTER") || clean.contains("M.TECH") || clean.contains("M.S") || clean.contains("MBA")) return MASTER;
        if (clean.contains("DOCTOR") || clean.contains("PHD") || clean.contains("PH.D")) return DOCTORATE;
        if (clean.contains("ASSOCIATE")) return ASSOCIATE;
        if (clean.contains("HIGH_SCHOOL") || clean.contains("SECONDARY")) return HIGH_SCHOOL;
        return null;
    }
}
