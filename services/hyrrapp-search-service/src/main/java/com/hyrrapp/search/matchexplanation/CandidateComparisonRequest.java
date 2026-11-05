package com.hyrrapp.search.matchexplanation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload for side-by-side match explanation comparison (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateComparisonRequest {

    private Long jobId;
    private List<Long> candidateIds;
}

