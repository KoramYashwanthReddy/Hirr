package com.hyrrapp.search.skillmatching;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic, explainable skill matching evaluation response (Module 66).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SkillMatchResponseDto {

    private Long jobId;
    private Long candidateId;
    private String jobTitle;
    private String candidateName;

    private SkillCoverageMetricsDto coverage;

    @Builder.Default
    private List<SkillMatchItemDto> matches = new ArrayList<>();

    @Builder.Default
    private List<String> matchedRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchedPreferredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingPreferredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> candidateAdditionalSkills = new ArrayList<>();

    private String summaryExplanation;
}
