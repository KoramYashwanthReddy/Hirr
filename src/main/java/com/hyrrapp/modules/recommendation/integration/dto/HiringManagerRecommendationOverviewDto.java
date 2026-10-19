package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepRecommendationDto;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated recommendation overview for Hiring Managers scoping candidate matches
 * and workflow actions to authorized requisitions.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HiringManagerRecommendationOverviewDto {

    private Long companyId;
    private Long managerUserId;
    private Long totalAuthorizedJobs;

    @Builder.Default
    private List<CandidateRecommendationDto> prioritizedCandidates = new ArrayList<>();

    @Builder.Default
    private List<InterviewPrepRecommendationDto> pendingInterviews = new ArrayList<>();

    private String complianceStatus;
}
