package com.hyrrapp.modules.company.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum CompanyRole {
    COMPANY_OWNER("Company Owner"),
    COMPANY_ADMIN("Company Admin"),
    RECRUITER("Recruiter"),
    HIRING_MANAGER("Hiring Manager"),
    INTERVIEWER("Interviewer");

    private final String displayName;

    CompanyRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @JsonCreator
    public static CompanyRole fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace(" ", "_").replace("-", "_");
        for (CompanyRole role : CompanyRole.values()) {
            if (role.name().equalsIgnoreCase(clean) || role.displayName.equalsIgnoreCase(value.trim())) {
                return role;
            }
        }
        if (clean.equals("COMPANYADMIN") || clean.equals("ADMIN")) return COMPANY_ADMIN;
        if (clean.equals("COMPANYOWNER") || clean.equals("OWNER")) return COMPANY_OWNER;
        if (clean.equals("HIRINGMANAGER") || clean.equals("MANAGER")) return HIRING_MANAGER;

        throw new IllegalArgumentException("Unknown company role: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}

