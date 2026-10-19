package com.hyrrapp.modules.recommendation.explainability.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Objective qualification status of an explanation factor.
 * Explicitly distinguishes verified matches from unverified or missing profile fields.
 */
@Getter
public enum FactorStatus {

    MATCHED(
            "Matched",
            "Supported by verified or declared profile and requisition records."
    ),
    NOT_MATCHED(
            "Not Matched",
            "Evidence indicates the requirement is explicitly not met under current criteria."
    ),
    UNVERIFIED(
            "Unverified",
            "Available information is insufficient to confirm or refute; missing profile data is never penalized as incompetence."
    ),
    NOT_APPLICABLE(
            "Not Applicable",
            "Factor is outside the operational scope of this recommendation family."
    );

    private final String displayName;
    private final String description;

    FactorStatus(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static FactorStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (FactorStatus s : FactorStatus.values()) {
            if (s.name().equalsIgnoreCase(clean) || s.displayName.equalsIgnoreCase(value.trim())) {
                return s;
            }
        }
        throw new IllegalArgumentException("Unknown factor status: " + value +
                ". Permitted: " + Arrays.toString(FactorStatus.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
