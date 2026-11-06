package com.hyrrapp.modules.resumeintelligence.qualifications.enums;

public enum QualificationsExtractionStatus {
    COMPLETED("Completed", "All qualification records extracted successfully"),
    COMPLETED_WITH_WARNINGS("Completed with Warnings", "Qualifications extracted with minor ambiguity or missing non-critical attributes"),
    PARTIALLY_EXTRACTED("Partially Extracted", "Some qualification sections or fields could not be resolved reliably"),
    AMBIGUOUS("Ambiguous", "Extracted qualification attributes contain conflicting or indeterminate data"),
    NOT_FOUND("Not Found", "No education, certification, project, or language records detected"),
    FAILED("Failed", "Deterministic qualification extraction engine encountered an unrecoverable error");

    private final String displayName;
    private final String description;

    QualificationsExtractionStatus(String displayName, String description) {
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

