package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepOverviewDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPreparationDossierDto;
import com.hyrrapp.modules.recommendation.dto.request.InterviewPrepFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.UpdatePrepChecklistRequest;

/**
 * Service contract for Module 20:
 * Hiring Manager, Interview & Interview Preparation Recommendation Engine.
 */
public interface InterviewPrepRecommendationService {

    /**
     * Retrieves prioritized, explainable interview and interview preparation recommendations
     * tailored to the authenticated interviewer or hiring manager.
     */
    PageResponse<InterviewPrepRecommendationDto> getInterviewPrepRecommendations(UserPrincipal principal, InterviewPrepFilterRequest request);

    /**
     * Retrieves an actionable preparation dossier for a specific interview, including candidate profile
     * briefing, job requirements, tailored question prompts, evaluation rubric, and preparation checklist status.
     */
    InterviewPreparationDossierDto getInterviewPreparationDossier(UserPrincipal principal, Long interviewId);

    /**
     * Calculates real operational metrics and preparation KPIs for the user's upcoming interviews and pipeline obligations.
     */
    InterviewPrepOverviewDto getInterviewPrepOverview(UserPrincipal principal);

    /**
     * Updates an interviewer's preparation checklist for an assigned interview.
     */
    InterviewPreparationDossierDto updatePrepChecklist(UserPrincipal principal, Long interviewId, UpdatePrepChecklistRequest request);

    /**
     * Dismisses an interview preparation recommendation card so it is suppressed from future attention feeds.
     */
    void dismissRecommendation(UserPrincipal principal, String recommendationId, String reason);

    /**
     * Retrieves pipeline applications and completed interview rounds awaiting Hiring Manager decision.
     */
    PageResponse<InterviewPrepRecommendationDto> getHiringManagerDecisions(UserPrincipal principal, int page, int size);
}
