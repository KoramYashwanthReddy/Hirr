package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.RecommendationDismissalRequest;
import com.hyrrapp.recommendation.dto.RecommendationFeedbackRequest;
import com.hyrrapp.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;
import java.util.Set;

public interface RecommendationFeedbackService {

    RecommendationFeedback submitFeedback(RecommendationPrincipal principal, RecommendationFeedbackRequest request);

    RecommendationFeedback dismissRecommendation(RecommendationPrincipal principal, RecommendationDismissalRequest request);

    RecommendationFeedback restoreDismissal(RecommendationPrincipal principal, RecommendationCategory category, Long targetId);

    Map<String, Object> getDismissalStatus(RecommendationPrincipal principal, RecommendationCategory category, Long targetId);

    Set<Long> getSuppressedTargetIds(Long userId, RecommendationCategory category);

    Page<RecommendationFeedback> getUserFeedbackHistory(RecommendationPrincipal principal, RecommendationCategory category, Pageable pageable);
}
