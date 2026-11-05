package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of educational qualification matching against job requirements (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EducationEvaluationResultDto {
    private QualificationLevel highestCompletedLevel;
    private QualificationMatchStatus qualificationMatchStatus;
    private String degreeMatched;
    private String fieldOfStudyMatched;
    @Builder.Default
    private Boolean equivalentDegreeAccepted = false;
    @Builder.Default
    private List<EligibilityEvidenceItemDto> evidence = new ArrayList<>();
}

