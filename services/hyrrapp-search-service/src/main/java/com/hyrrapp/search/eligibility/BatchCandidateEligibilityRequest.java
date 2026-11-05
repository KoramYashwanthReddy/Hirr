package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Batch request for multi-candidate eligibility screening against a job requisition (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchCandidateEligibilityRequest {
    private Long jobId;
    @Builder.Default
    private List<Long> candidateIds = new ArrayList<>();
    private JobEligibilityRequirementDto jobRequirements;
}

