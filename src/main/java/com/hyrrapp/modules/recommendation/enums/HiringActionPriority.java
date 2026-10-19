package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Priority weighting levels for hiring action recommendations.
 */
@Getter
public enum HiringActionPriority {

    CRITICAL(4, "Critical", "Requires immediate attention due to imminent deadline or severe pipeline blockage."),
    HIGH(3, "High", "Significant obligation or active candidate waiting beyond acceptable SLA threshold."),
    MEDIUM(2, "Medium", "Standard actionable step necessary to advance hiring workflow."),
    LOW(1, "Low", "Non-urgent improvement, background check, or housekeeping task.");

    private final int weight;
    private final String displayName;
    private final String description;

    HiringActionPriority(int weight, String displayName, String description) {
        this.weight = weight;
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static HiringActionPriority fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase();
        for (HiringActionPriority p : HiringActionPriority.values()) {
            if (p.name().equalsIgnoreCase(clean) || p.displayName.equalsIgnoreCase(value.trim())) {
                return p;
            }
        }
        throw new IllegalArgumentException("Unknown priority: " + value +
                ". Permitted values: " + Arrays.toString(HiringActionPriority.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
