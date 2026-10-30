package com.hyrrapp.modules.hiringmanager.enums;

public enum ApprovalStageStatus {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    CHANGES_REQUESTED("Changes Requested"),
    SKIPPED("Skipped");

    private final String displayName;

    ApprovalStageStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static ApprovalStageStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace(" ", "_").replace("-", "_");
        for (ApprovalStageStatus status : ApprovalStageStatus.values()) {
            if (status.name().equalsIgnoreCase(clean)) {
                return status;
            }
        }
        return null;
    }
}

