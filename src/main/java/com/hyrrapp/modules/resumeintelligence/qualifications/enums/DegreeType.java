package com.hyrrapp.modules.resumeintelligence.qualifications.enums;

public enum DegreeType {
    BACHELORS("Bachelor's Degree", "Four-year undergraduate degree (B.S., B.A., B.Tech, B.E., etc.)"),
    MASTERS("Master's Degree", "Postgraduate graduate degree (M.S., M.A., M.Tech, MBA, etc.)"),
    DOCTORATE("Doctorate / Ph.D.", "Doctoral degree or professional doctorate (Ph.D., Ed.D., M.D., etc.)"),
    ASSOCIATE("Associate Degree", "Two-year undergraduate associate degree or vocational diploma"),
    DIPLOMA("Diploma / Certificate", "Postgraduate or vocational diploma"),
    HIGH_SCHOOL("High School / Secondary", "High school diploma, GED, secondary school, or equivalent"),
    CERTIFICATE("Certificate", "Academic or vocational completion certificate"),
    OTHER("Other", "Unclassified academic qualification explicitly stated");

    private final String displayName;
    private final String description;

    DegreeType(String displayName, String description) {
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

