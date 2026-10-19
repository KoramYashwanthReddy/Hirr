package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Whitelisted sorting dimensions for recommendation requests.
 * Prevents arbitrary SQL injection, preserves recommendation relevance defaults,
 * and guarantees stable ordering across pagination boundaries.
 */
@Getter
public enum RecommendationSortField {

    RELEVANCE("relevance", "Algorithmic composite ranking score with deterministic tie-breaker."),
    MATCH_SCORE("matchScore", "Primary deterministic match score (0-100)."),
    RECENT("recent", "Creation or posting timestamp (newest first)."),
    SALARY_DESC("salary_desc", "Highest salary opportunity first."),
    SALARY_ASC("salary_asc", "Lowest salary opportunity first."),
    EXPERIENCE("experience", "Experience level / years of experience."),
    COMPANY("company", "Company name alphabetical ordering."),
    TITLE("title", "Job or opportunity title alphabetical ordering.");

    private final String apiValue;
    private final String description;

    RecommendationSortField(String apiValue, String description) {
        this.apiValue = apiValue;
        this.description = description;
    }

    @JsonCreator
    public static RecommendationSortField fromString(String value) {
        if (value == null || value.isBlank()) {
            return RELEVANCE;
        }
        String clean = value.trim().toLowerCase().replace("-", "_");
        for (RecommendationSortField field : RecommendationSortField.values()) {
            if (field.name().equalsIgnoreCase(clean) || field.apiValue.equalsIgnoreCase(clean)) {
                return field;
            }
        }
        // Common alias mappings
        if ("score".equalsIgnoreCase(clean) || "compatibility".equalsIgnoreCase(clean)) {
            return MATCH_SCORE;
        }
        if ("date".equalsIgnoreCase(clean) || "created_at".equalsIgnoreCase(clean) || "newest".equalsIgnoreCase(clean)) {
            return RECENT;
        }
        if ("salary".equalsIgnoreCase(clean)) {
            return SALARY_DESC;
        }
        throw new IllegalArgumentException("Unknown sort field: " + value +
                ". Whitelisted values: " + Arrays.toString(RecommendationSortField.values()));
    }

    @JsonValue
    public String toValue() {
        return this.apiValue;
    }
}
