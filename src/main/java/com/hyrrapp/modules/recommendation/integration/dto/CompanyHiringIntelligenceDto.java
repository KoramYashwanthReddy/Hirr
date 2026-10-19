package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Authoritative composite hiring intelligence and recommendation telemetry for
 * Company Owners and Company Administrators (Module 35).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyHiringIntelligenceDto {

    private Long companyId;
    private String companyName;
    private String userRole; // COMPANY_OWNER, COMPANY_ADMIN, ADMIN, SUPER_ADMIN
    private Long userId;

    // Overview KPIs
    private Long activeJobs;
    private Long totalApplications;
    private Long candidatesUnderReview;
    private Long scheduledInterviews;
    private Long pendingEvaluations;
    private Long openPositions;
    private Double averageMatchScore;

    // Pipeline Distribution across actual stages
    @Builder.Default
    private List<PipelineStageDistributionDto> pipelineDistribution = new ArrayList<>();

    // Real detected bottlenecks
    @Builder.Default
    private List<HiringBottleneckDto> bottlenecks = new ArrayList<>();

    // Recommended hiring actions and task recommendations
    @Builder.Default
    private List<HiringActionRecommendationDto> recommendedHiringActions = new ArrayList<>();

    // Top matched candidates across active jobs
    @Builder.Default
    private List<CandidateRecommendationDto> topCandidateMatches = new ArrayList<>();

    // Job-by-job comparison telemetry
    @Builder.Default
    private List<CompanyJobComparisonDto> jobComparisons = new ArrayList<>();

    // Telemetry metadata
    private String freshnessStatus;
    private Long cachedAtTimestamp;
    private String rankingVersion;
}
