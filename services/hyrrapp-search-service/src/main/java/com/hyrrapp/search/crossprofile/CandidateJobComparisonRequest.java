package com.hyrrapp.search.crossprofile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Request to compare multiple candidate profiles against a specific job requisition's requirements (Module 69).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateJobComparisonRequest {

    private Long jobId;

    @Builder.Default
    private List<Long> candidateIds = new ArrayList<>();

    @Builder.Default
    private List<ProfileSkillSummaryDto> inlineCandidates = new ArrayList<>();
}

