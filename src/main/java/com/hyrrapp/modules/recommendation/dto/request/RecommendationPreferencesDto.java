package com.hyrrapp.modules.recommendation.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.*;

/**
 * User-level recommendation customization preferences.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationPreferencesDto {

    @Builder.Default
    @Pattern(regexp = "EXPLORATORY|BALANCED|STRICT", message = "Discovery pace must be EXPLORATORY, BALANCED, or STRICT")
    private String discoveryPace = "BALANCED";

    @Builder.Default
    private Boolean includeRemoteOutsideCountry = false;

    @Builder.Default
    private Boolean notifyOnHighConfidenceMatch = true;

    @Min(value = 50, message = "Minimum score threshold cannot be less than 50")
    @Max(value = 95, message = "Minimum score threshold cannot exceed 95")
    @Builder.Default
    private Integer minMatchScoreThreshold = 70;

    private java.util.List<String> preferredJobTypes;

    private java.util.List<String> preferredLocations;

    private java.util.List<String> excludedCategories;

    private java.util.List<String> enabledCategories;
}
