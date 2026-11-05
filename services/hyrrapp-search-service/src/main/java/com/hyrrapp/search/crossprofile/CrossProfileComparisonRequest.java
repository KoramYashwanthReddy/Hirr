package com.hyrrapp.search.crossprofile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Request payload for cross-profile skill and competency comparison (Module 69).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossProfileComparisonRequest {

    @Builder.Default
    private List<Long> candidateIds = new ArrayList<>();

    private Long targetJobId;

    @Builder.Default
    private List<String> targetCompetencyIds = new ArrayList<>();

    // Optional inline profiles for testing/in-memory comparisons
    @Builder.Default
    private List<ProfileSkillSummaryDto> inlineCandidateProfiles = new ArrayList<>();
}

