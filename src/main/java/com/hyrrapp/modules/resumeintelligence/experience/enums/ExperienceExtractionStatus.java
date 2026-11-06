package com.hyrrapp.modules.resumeintelligence.experience.enums;

public enum ExperienceExtractionStatus {
    COMPLETED("Extraction Completed", "Successfully extracted all employment records"),
    COMPLETED_WITH_WARNINGS("Completed with Warnings", "Extracted employment records with warnings"),
    PARTIALLY_EXTRACTED("Partially Extracted", "Partially extracted employment records with missing fields"),
    AMBIGUOUS("Ambiguous Records", "Employment records detected but contained ambiguous dates or boundaries"),
    NOT_FOUND("No Records Found", "No employment records detected in resume"),
    FAILED("Extraction Failed", "Employment extraction failed");

    private final String displayName;
    private final String description;

    ExperienceExtractionStatus(String displayName, String description) {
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

