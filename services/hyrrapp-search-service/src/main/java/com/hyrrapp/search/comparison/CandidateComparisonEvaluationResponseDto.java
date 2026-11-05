package com.hyrrapp.search.comparison;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Complete side-by-side comparison and evaluation result for a candidate cohort against a job requisition (Module 70).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateComparisonEvaluationResponseDto {

    private String comparisonId;
    private String comparisonName;
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private Long companyId;

    private LocalDateTime evaluatedAt;
    private String scoringConfigVersion;
    private int candidateCount;

    @Builder.Default
    private List<CandidateEvaluationSummaryDto> candidates = new ArrayList<>();

    @Builder.Default
    private List<ComparisonMatrixRowDto> matrixRows = new ArrayList<>();

    @Builder.Default
    private List<ComparativeInsightDto> insights = new ArrayList<>();

    private String overallSummary;
}

