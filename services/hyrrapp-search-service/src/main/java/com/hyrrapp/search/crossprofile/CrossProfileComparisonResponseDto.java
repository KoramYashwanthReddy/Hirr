package com.hyrrapp.search.crossprofile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Comprehensive cross-profile skill and competency comparison response (Module 69).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossProfileComparisonResponseDto {

    private int candidateCount;

    @Builder.Default
    private List<ProfileSkillSummaryDto> candidates = new ArrayList<>();

    @Builder.Default
    private List<String> sharedAllSkills = new ArrayList<>();

    @Builder.Default
    private List<String> sharedSubsetSkills = new ArrayList<>();

    @Builder.Default
    private Map<Long, List<String>> uniqueSkillsByCandidate = new HashMap<>();

    @Builder.Default
    private List<SkillComparisonItemDto> complementarySkills = new ArrayList<>();

    @Builder.Default
    private List<CompetencyCoverageDto> competencyCoverage = new ArrayList<>();

    @Builder.Default
    private List<SkillComparisonItemDto> skillComparisonMatrix = new ArrayList<>();

    private double sharedSkillCoveragePercent;
    private double competencyCoveragePercent;

    private String comparisonSummary;

    @Builder.Default
    private String disclaimer = "Cross-profile skill and competency comparison is calculated deterministically from recorded profile data. Similarity or complementary metrics do not constitute an automated hiring recommendation.";
}

