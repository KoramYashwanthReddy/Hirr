package com.hyrrapp.modules.resumeintelligence.contact.enums;

/**
 * Aggregate completion status of contact and personal information extraction.
 */
public enum ContactExtractionStatus {
    COMPLETED("Contact information extracted successfully"),
    COMPLETED_WITH_WARNINGS("Contact information extracted with warnings"),
    PARTIALLY_EXTRACTED("Partial contact details found; key fields missing"),
    AMBIGUOUS("Ambiguous contact candidates detected requiring review"),
    NOT_FOUND("No reliable contact details detected"),
    FAILED("Contact extraction execution failed");

    private final String description;

    ContactExtractionStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}

