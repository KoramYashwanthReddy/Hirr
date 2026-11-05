package com.hyrrapp.search.matchexplanation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Configurable, versioned dimension weights and scoring parameters (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchScoringConfigDto {

    @Builder.Default
    private String version = "v1.0.0";

    @Builder.Default
    private String status = "ACTIVE";

    @Builder.Default
    private LocalDate effectiveDate = LocalDate.now();

    // Default canonical weights summing to 1.00
    @Builder.Default
    private double requiredSkillsWeight = 0.35;

    @Builder.Default
    private double preferredSkillsWeight = 0.10;

    @Builder.Default
    private double relevantExperienceWeight = 0.25;

    @Builder.Default
    private double educationWeight = 0.15;

    @Builder.Default
    private double certificationsWeight = 0.15;

    @Builder.Default
    private int roundingDecimals = 1;

    /**
     * Validates that all weights are non-negative and sum to 1.0 (with 0.001 tolerance).
     */
    public boolean isValid() {
        if (requiredSkillsWeight < 0 || preferredSkillsWeight < 0 ||
                relevantExperienceWeight < 0 || educationWeight < 0 || certificationsWeight < 0) {
            return false;
        }
        double sum = requiredSkillsWeight + preferredSkillsWeight +
                relevantExperienceWeight + educationWeight + certificationsWeight;
        return Math.abs(sum - 1.0) <= 0.001;
    }
}

