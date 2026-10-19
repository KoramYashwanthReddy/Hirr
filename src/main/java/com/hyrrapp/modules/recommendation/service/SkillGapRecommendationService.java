package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.UserLearningObjectiveDto;
import com.hyrrapp.modules.recommendation.dto.request.UserLearningObjectiveRequest;
import com.hyrrapp.modules.recommendation.dto.response.LearningProgressSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillGapAnalysisResponseDto;

import java.util.List;

/**
 * Service contract for Skills Gap, Career Growth & Learning Recommendations (Module 15).
 */
public interface SkillGapRecommendationService {

    /**
     * Conducts a personalized skills gap and career-readiness analysis for the authenticated user
     * against target career requirements derived from eligible active jobs and user preferences.
     *
     * @param principal  authenticated user principal
     * @param targetRole optional specific target role or career title (defaults to user's desired job titles)
     * @return comprehensive skills gap and career readiness response
     */
    SkillGapAnalysisResponseDto analyzeSkillGap(UserPrincipal principal, String targetRole);

    /**
     * Retrieves prioritized, actionable skill gap recommendations with market demand scores.
     *
     * @param principal  authenticated user principal
     * @param targetRole optional target role
     * @param limit      max recommendations to return
     * @return list of prioritized skill gap recommendations
     */
    List<SkillGapRecommendationDto> getPrioritizedSkillRecommendations(UserPrincipal principal, String targetRole, int limit);

    /**
     * Retrieves all learning objectives for the authenticated user.
     *
     * @param principal authenticated user principal
     * @return list of learning objectives
     */
    List<UserLearningObjectiveDto> getUserLearningObjectives(UserPrincipal principal);

    /**
     * Creates a new learning objective for the authenticated user.
     *
     * @param principal authenticated user principal
     * @param request   learning objective creation request
     * @return created learning objective DTO
     */
    UserLearningObjectiveDto createLearningObjective(UserPrincipal principal, UserLearningObjectiveRequest request);

    /**
     * Updates an existing learning objective status, priority, notes, or target date.
     *
     * @param principal   authenticated user principal
     * @param objectiveId learning objective ID
     * @param request     update payload
     * @return updated learning objective DTO
     */
    UserLearningObjectiveDto updateLearningObjective(UserPrincipal principal, Long objectiveId, UserLearningObjectiveRequest request);

    /**
     * Deletes or dismisses a learning objective.
     *
     * @param principal   authenticated user principal
     * @param objectiveId learning objective ID
     */
    void deleteLearningObjective(UserPrincipal principal, Long objectiveId);

    /**
     * Retrieves progress metrics for the authenticated user's learning objectives.
     *
     * @param principal authenticated user principal
     * @return learning progress summary
     */
    LearningProgressSummaryDto getLearningProgressSummary(UserPrincipal principal);
}
