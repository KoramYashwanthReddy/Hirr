package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of professional certifications evaluation (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificationEvaluationResultDto {
    @Builder.Default
    private Integer totalRequired = 0;
    @Builder.Default
    private Integer matchedRequired = 0;
    @Builder.Default
    private Integer totalPreferred = 0;
    @Builder.Default
    private Integer matchedPreferred = 0;
    @Builder.Default
    private Integer expiredCount = 0;
    @Builder.Default
    private Integer unverifiedCount = 0;
    @Builder.Default
    private List<EligibilityEvidenceItemDto> evidence = new ArrayList<>();
}

