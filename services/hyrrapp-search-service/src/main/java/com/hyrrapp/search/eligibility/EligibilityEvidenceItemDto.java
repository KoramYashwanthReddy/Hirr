package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Granular evidence item documenting verification of an individual eligibility rule (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EligibilityEvidenceItemDto {
    private EligibilityDimension dimension;
    private String criterionName;
    @Builder.Default
    private Boolean mandatory = true;
    private String requiredValue;
    private String candidateValue;
    private String evaluationStatus;
    private Boolean passed;
    private String explanation;
}

