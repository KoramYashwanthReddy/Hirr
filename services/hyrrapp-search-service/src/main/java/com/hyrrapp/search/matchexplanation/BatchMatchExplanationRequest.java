package com.hyrrapp.search.matchexplanation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload for batch match explanation across multiple candidates (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchMatchExplanationRequest {

    private Long jobId;
    private List<Long> candidateIds;
    @Builder.Default
    private Boolean excludeIneligible = false;
}

