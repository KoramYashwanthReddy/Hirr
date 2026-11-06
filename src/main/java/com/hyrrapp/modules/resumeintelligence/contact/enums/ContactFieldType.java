package com.hyrrapp.modules.resumeintelligence.contact.enums;

/**
 * Types of contact and personal identity fields extracted from resumes.
 */
public enum ContactFieldType {
    NAME("Full Name"),
    FIRST_NAME("First Name"),
    LAST_NAME("Last Name"),
    EMAIL("Email Address"),
    PHONE("Phone Number"),
    LOCATION("Location / Address"),
    CITY("City"),
    STATE("State / Region"),
    COUNTRY("Country"),
    POSTAL_CODE("Postal Code"),
    LINKEDIN("LinkedIn Profile"),
    GITHUB("GitHub Profile"),
    PORTFOLIO("Personal Portfolio"),
    WEBSITE("Personal Website"),
    OTHER_LINK("Professional Link");

    private final String displayName;

    ContactFieldType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}

