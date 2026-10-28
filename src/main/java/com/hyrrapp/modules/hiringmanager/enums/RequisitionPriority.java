package com.hyrrapp.modules.hiringmanager.enums;

public enum RequisitionPriority {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    private final String displayName;

    RequisitionPriority(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static RequisitionPriority fromString(String value) {
        if (value == null || value.isBlank()) {
            return MEDIUM;
        }
        String clean = value.trim().toUpperCase();
        for (RequisitionPriority p : RequisitionPriority.values()) {
            if (p.name().equalsIgnoreCase(clean)) {
                return p;
            }
        }
        return MEDIUM;
    }
}
