package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Lifecycle states for hiring action recommendations and recruiter tasks.
 */
@Getter
public enum HiringActionStatus {

    RECOMMENDED("Recommended", "Action detected and actively recommended by the engine."),
    IN_PROGRESS("In Progress", "Recruiter or hiring manager has acknowledged and commenced work."),
    COMPLETED("Completed", "Underlying hiring action or prerequisite has been finished."),
    DISMISSED("Dismissed", "Suppressed by recruiter feedback; removed from active attention."),
    EXPIRED("Expired", "Action is no longer relevant due to requisition closure or candidate withdrawal.");

    private final String displayName;
    private final String description;

    HiringActionStatus(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static HiringActionStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (HiringActionStatus s : HiringActionStatus.values()) {
            if (s.name().equalsIgnoreCase(clean) || s.displayName.equalsIgnoreCase(value.trim())) {
                return s;
            }
        }
        throw new IllegalArgumentException("Unknown status: " + value +
                ". Permitted values: " + Arrays.toString(HiringActionStatus.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
