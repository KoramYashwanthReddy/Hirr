package com.hyrrapp.modules.calendar.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum ConflictResolutionStatus {
    PENDING,
    RESOLVED,
    IGNORED,
    UNRESOLVED;

    @JsonCreator
    public static ConflictResolutionStatus fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String clean = value.trim().toUpperCase();
        if ("UNRESOLVED".equals(clean)) {
            return PENDING;
        }
        for (ConflictResolutionStatus status : values()) {
            if (status.name().equalsIgnoreCase(clean)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown ConflictResolutionStatus: " + value);
    }
}
