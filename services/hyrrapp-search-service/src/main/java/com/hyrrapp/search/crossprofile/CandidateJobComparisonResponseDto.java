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
 * Cross-profile comparison response against a specific job requisition's requirements (Module 69).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateJobComparisonResponseDto {

    private Long jobId;
    private String jobTitle;
    private String companyName;

    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> preferredSkills = new ArrayList<>();

    @Builder.Default
    private List<ProfileSkillSummaryDto> candidates = new ArrayList<>();

    @Builder.Default
    private List<String> sharedJobSkills = new ArrayList<>();

    @Builder.Default
    private Map<Long, List<String>> candidateStrengths = new HashMap<>();

    @Builder.Default
    private List<String> commonGaps = new ArrayList<>();

    @Builder.Default
    private List<SkillComparisonItemDto> requirementComparisonMatrix = new ArrayList<>();

    private String comparisonSummary;

    @Builder.Default
    private String disclaimer = "Cross-profile job requirement comparison evaluates recorded candidate skills against configured requisition requirements. This is an informational assessment and does not constitute an automated hiring decision.";
}

