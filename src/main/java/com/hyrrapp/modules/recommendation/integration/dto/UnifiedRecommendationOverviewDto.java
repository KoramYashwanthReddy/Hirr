package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.dto.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Role-aware unified overview aggregating top recommendations across multiple eligible categories.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnifiedRecommendationOverviewDto {

    private String userRole;
    private Long userId;

    // Job Seeker Families
    @Builder.Default
    private List<JobRecommendationDto> topJobs = new ArrayList<>();

    @Builder.Default
    private List<CompanyRecommendationDto> topCompanies = new ArrayList<>();

    @Builder.Default
    private List<PeopleRecommendationDto> topPeople = new ArrayList<>();

    @Builder.Default
    private List<SkillGapRecommendationDto> topSkills = new ArrayList<>();

    // Recruiter / Hiring Families
    @Builder.Default
    private List<CandidateRecommendationDto> topCandidates = new ArrayList<>();

    @Builder.Default
    private List<HiringActionRecommendationDto> topHiringActions = new ArrayList<>();

    @Builder.Default
    private List<InterviewPrepRecommendationDto> topInterviewPrep = new ArrayList<>();

    private String rankingVersion;
    private Long activeExperimentId;
    private String activeExperimentVariant;
}
