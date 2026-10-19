package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPreparationDossierDto;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated recommendation overview for Interviewers scoping preparation dossiers,
 * rubrics, and assigned candidate background.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewerRecommendationOverviewDto {

    private Long interviewerUserId;
    private Long upcomingInterviewsCount;

    @Builder.Default
    private List<InterviewPrepRecommendationDto> assignedInterviews = new ArrayList<>();

    @Builder.Default
    private List<InterviewPreparationDossierDto> recentDossiers = new ArrayList<>();
}
