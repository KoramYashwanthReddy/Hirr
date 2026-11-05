package com.hyrrapp.search.matchexplanation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Side-by-side match explanation and evidence comparison for multiple candidates (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateComparisonResponseDto {

    private Long jobId;
    private String jobTitle;

    @Builder.Default
    private List<CandidateMatchExplanationResponseDto> candidates = new ArrayList<>();

    // Requirement Key -> CandidateId -> Evaluation Status / Evidence Summary
    @Builder.Default
    private Map<String, Map<Long, String>> comparisonMatrix = new HashMap<>();

    private String comparisonSummary;
}

