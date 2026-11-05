package com.hyrrapp.search.comparison;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Request payload to evaluate a candidate cohort against a common job requisition (Module 70).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateComparisonEvaluationRequest {

    private Long jobId;

    @Builder.Default
    private List<Long> candidateIds = new ArrayList<>();

    private String comparisonName;

    @Builder.Default
    private Boolean refreshEvaluations = false;
}

