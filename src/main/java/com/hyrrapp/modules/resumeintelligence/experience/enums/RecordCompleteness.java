package com.hyrrapp.modules.resumeintelligence.experience.enums;

public enum RecordCompleteness {
    COMPLETE("Complete", "Company, job title, and dates present"),
    MISSING_DATES("Missing Dates", "Missing start date or end date"),
    MISSING_TITLE("Missing Title", "Job title could not be identified"),
    MISSING_COMPANY("Missing Company", "Employer organization could not be identified"),
    INCOMPLETE("Incomplete", "Multiple core fields missing");

    private final String displayName;
    private final String description;

    RecordCompleteness(String displayName, String description) {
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

