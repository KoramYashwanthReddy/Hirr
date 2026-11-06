package com.hyrrapp.modules.resumeintelligence.contact.enums;

/**
 * Validation and reliability status for an individual extracted contact field.
 */
public enum ContactFieldStatus {
    EXTRACTED("Extracted with high confidence"),
    AMBIGUOUS("Ambiguous value; multiple interpretations found"),
    INVALID("Invalid syntax or failed bounds check"),
    NOT_FOUND("Not detected in document"),
    REQUIRES_REVIEW("Extracted but requires candidate verification");

    private final String description;

    ContactFieldStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}

