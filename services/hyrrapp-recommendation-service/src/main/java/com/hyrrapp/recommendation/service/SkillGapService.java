package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.SkillGapAnalysisResponseDto;
import com.hyrrapp.recommendation.dto.UserLearningObjectiveDto;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;

import java.util.List;

public interface SkillGapService {

    SkillGapAnalysisResponseDto analyzeSkillGap(RecommendationPrincipal principal, String targetRole);

    List<String> getPrioritizedSkillRecommendations(RecommendationPrincipal principal, String targetRole, int limit);

    List<UserLearningObjectiveDto> getUserLearningObjectives(RecommendationPrincipal principal);

    UserLearningObjectiveDto createLearningObjective(RecommendationPrincipal principal, UserLearningObjectiveDto request);

    UserLearningObjectiveDto updateLearningObjective(RecommendationPrincipal principal, Long id, UserLearningObjectiveDto request);

    void deleteLearningObjective(RecommendationPrincipal principal, Long id);

    com.hyrrapp.recommendation.dto.LearningProgressSummaryDto getLearningProgress(RecommendationPrincipal principal);
}
