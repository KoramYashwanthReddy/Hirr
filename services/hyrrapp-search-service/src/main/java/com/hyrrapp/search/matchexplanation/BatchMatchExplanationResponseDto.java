package com.hyrrapp.search.matchexplanation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Batch match explanation response with aggregate metrics and sorted candidate evaluations (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchMatchExplanationResponseDto {

    private Long jobId;
    private String jobTitle;
    private int totalEvaluated;
    private int eligibleCount;
    private int ineligibleCount;
    private double averageMatchScore;

    @Builder.Default
    private List<CandidateMatchExplanationResponseDto> evaluations = new ArrayList<>();
}

