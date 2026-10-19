package com.hyrrapp.modules.recommendation.dto.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Representation of a recommendation feature flag's operational status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationFeatureFlagDto {

    private String flagKey;
    private String name;
    private String description;
    private String category;
    private boolean enabled;
    private String source; // e.g., "FEATURE_FLAG_ENGINE", "DATABASE_CONFIG", "SPRING_PROPERTY"
    private boolean isOverridden;
}
