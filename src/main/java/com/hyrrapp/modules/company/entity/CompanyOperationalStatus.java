package com.hyrrapp.modules.company.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Operational lifecycle status for a registered HirrApp Company / Tenant.
 * Distinct from regulatory verification status.
 */
public enum CompanyOperationalStatus {
    PENDING_ACTIVATION("Pending Activation"),
    UNDER_VERIFICATION("Under Verification"),
    ACTIVE("Active"),
    SUSPENDED("Suspended"),
    DEACTIVATED("Deactivated");

    private final String displayName;

    CompanyOperationalStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @JsonCreator
    public static CompanyOperationalStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace(" ", "_").replace("-", "_");
        for (CompanyOperationalStatus status : CompanyOperationalStatus.values()) {
            if (status.name().equalsIgnoreCase(clean) || status.displayName.equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        if (clean.equals("APPROVED")) return ACTIVE;
        if (clean.equals("DELETED")) return DEACTIVATED;
        throw new IllegalArgumentException("Unknown company operational status: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
