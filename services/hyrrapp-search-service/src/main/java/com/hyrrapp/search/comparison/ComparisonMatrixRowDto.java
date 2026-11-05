package com.hyrrapp.search.comparison;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * Standardized row in the side-by-side candidate comparison matrix (Module 70).
 * <p>
 * Maps a single requirement or evaluation criterion across all candidates in the cohort.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComparisonMatrixRowDto {

    private ComparisonEvaluationDimension dimension;
    private String criterionKey;
    private String criterionLabel;
    private boolean required;

    // CandidateId -> Formatted Evaluation Display Value (e.g. "Satisfied (Java)", "5.5 Yrs", "Bachelor's Degree")
    @Builder.Default
    private Map<Long, String> valuesPerCandidate = new HashMap<>();

    // CandidateId -> Standardized Status Code (e.g. "SATISFIED", "PARTIAL", "MISSING", "NOT_RECORDED", "NOT_EVALUATED")
    @Builder.Default
    private Map<Long, String> statusPerCandidate = new HashMap<>();

    private String requirementBenchmark;
    private String notes;
}

