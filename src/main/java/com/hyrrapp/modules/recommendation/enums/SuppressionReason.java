package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Categorical explanation reasons why a recommendation was suppressed, penalized, or excluded.
 */
@Getter
public enum SuppressionReason {

    EXACT_DUPLICATE(
            "Exact Duplicate",
            "Identical entity target ID already present in the recommendation pool."
    ),
    NEAR_DUPLICATE_CLUSTER(
            "Near Duplicate Cluster",
            "Substantially identical role, company, and location attributes exceeding diversity thresholds."
    ),
    STALE_CLOSED_OR_EXPIRED(
            "Stale, Closed or Expired",
            "Underlying entity is no longer active, closed, expired, or completed."
    ),
    USER_DISMISSED(
            "User Dismissed",
            "Actively suppressed by user dismissal, 'not interested', or negative feedback."
    ),
    IMPRESSION_FATIGUE(
            "Impression Fatigue",
            "Repeatedly rendered in recent view sessions without interaction; subject to frequency cooldown."
    ),
    ATTRIBUTE_CONCENTRATION_CAP(
            "Attribute Concentration Cap",
            "Relegated or capped because the company or domain exceeds the maximum allowed representation in top results."
    );

    private final String displayName;
    private final String description;

    SuppressionReason(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static SuppressionReason fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (SuppressionReason r : SuppressionReason.values()) {
            if (r.name().equalsIgnoreCase(clean) || r.displayName.equalsIgnoreCase(value.trim())) {
                return r;
            }
        }
        throw new IllegalArgumentException("Unknown suppression reason: " + value +
                ". Permitted: " + Arrays.toString(SuppressionReason.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
