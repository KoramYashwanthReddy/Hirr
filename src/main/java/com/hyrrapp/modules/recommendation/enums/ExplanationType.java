package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Standard classification taxonomy for explainable recommendation reasons.
 */
@Getter
public enum ExplanationType {

    SKILL_MATCH("Skills Match", "Overlap between candidate skills and required technical competencies."),
    LOCATION_MATCH("Location Match", "Job or candidate is situated within target geographic preferences."),
    JOB_PREFERENCE_MATCH("Preference Match", "Matches desired job titles, employment types, or work mode."),
    EXPERIENCE_MATCH("Experience Match", "Candidate years of experience and seniority level align with the role."),
    INDUSTRY_MATCH("Industry Match", "Active in the same or closely aligned industry domain."),
    CAREER_GOAL_MATCH("Career Goal Match", "Directly advances the user's recorded career trajectory."),
    PROFESSIONAL_INTEREST("Professional Interest", "Aligned with followed companies, topics, or network activity."),
    RELATED_JOB("Related Role", "Shares title, seniority, or functional duties with a viewed posting."),
    POPULARITY("Trending Demand", "High application velocity or top employer interest in the market."),
    RECENCY("Fresh Opening", "Recently published requisition seeking immediate applicants.");

    private final String displayName;
    private final String description;

    ExplanationType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static ExplanationType fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (ExplanationType t : ExplanationType.values()) {
            if (t.name().equalsIgnoreCase(clean) || t.displayName.equalsIgnoreCase(value.trim())) {
                return t;
            }
        }
        throw new IllegalArgumentException("Unknown explanation type: " + value +
                ". Permitted values: " + Arrays.toString(ExplanationType.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
