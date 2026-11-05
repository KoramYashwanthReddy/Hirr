package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of professional experience evaluation including interval deduplication (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExperienceEvaluationResultDto {
    private Double totalExperienceYears;
    private ExperienceMatchStatus totalExperienceStatus;
    private Double relevantExperienceYears;
    private ExperienceMatchStatus relevantExperienceStatus;
    @Builder.Default
    private Boolean overlappingPeriodsDetected = false;
    @Builder.Default
    private Integer deduplicatedMonths = 0;
    @Builder.Default
    private List<EligibilityEvidenceItemDto> evidence = new ArrayList<>();
}

