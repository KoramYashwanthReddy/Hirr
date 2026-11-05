package com.hyrrapp.search.matchexplanation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Breakdown of a single scoring dimension (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DimensionScoreDto {

    private MatchScoringDimension dimension;
    private String dimensionName;
    private double rawScore;               // 0.0 - 100.0
    private double weight;                 // e.g. 0.35
    private double weightedContribution;    // rawScore * weight
    private String statusExplanation;
    @Builder.Default
    private boolean applicable = true;
}

