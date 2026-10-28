package com.hyrrapp.modules.jobs.taxonomy.enums;

import lombok.Getter;

@Getter
public enum EmploymentTypeClassification {
    FULL_TIME("Full-time", "Standard full-time employment with core business hours"),
    PART_TIME("Part-time", "Part-time employment with reduced schedule"),
    CONTRACT("Contract", "Fixed-term, independent, or third-party contract"),
    TEMPORARY("Temporary", "Seasonal, interim, or temporary assignment"),
    INTERNSHIP("Internship", "Academic, co-op, or career development internship"),
    FREELANCE("Freelance", "Independent project-based freelance agreement");

    private final String displayName;
    private final String description;

    EmploymentTypeClassification(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public static EmploymentTypeClassification fromString(String text) {
        if (text == null || text.isBlank()) {
            return FULL_TIME;
        }
        String clean = text.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (EmploymentTypeClassification c : values()) {
            if (c.name().equalsIgnoreCase(clean) || c.displayName.equalsIgnoreCase(text.trim())) {
                return c;
            }
        }
        return null;
    }
}
