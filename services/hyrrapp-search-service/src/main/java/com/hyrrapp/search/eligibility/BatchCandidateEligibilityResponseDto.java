package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Batch multi-candidate eligibility response ranked by compliance (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchCandidateEligibilityResponseDto {
    private Long jobId;
    private String jobTitle;
    @Builder.Default
    private Integer totalEvaluated = 0;
    @Builder.Default
    private Integer eligibleCount = 0;
    @Builder.Default
    private Integer potentiallyEligibleCount = 0;
    @Builder.Default
    private Integer ineligibleCount = 0;
    @Builder.Default
    private Integer insufficientInfoCount = 0;
    @Builder.Default
    private List<CandidateEligibilityResponseDto> results = new ArrayList<>();
}

