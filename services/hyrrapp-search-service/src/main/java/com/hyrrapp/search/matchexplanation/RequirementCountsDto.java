package com.hyrrapp.search.matchexplanation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Quantitative requirement satisfaction summary distinguishing required from preferred (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequirementCountsDto {

    // Mandatory / Required Requirements
    @Builder.Default
    private int totalRequired = 0;
    @Builder.Default
    private int satisfiedRequired = 0;
    @Builder.Default
    private int partiallySatisfiedRequired = 0;
    @Builder.Default
    private int notSatisfiedRequired = 0;
    @Builder.Default
    private int insufficientInformationRequired = 0;

    // Desirable / Preferred Requirements
    @Builder.Default
    private int totalPreferred = 0;
    @Builder.Default
    private int satisfiedPreferred = 0;
    @Builder.Default
    private int missingPreferred = 0;
    @Builder.Default
    private int insufficientInformationPreferred = 0;
}

