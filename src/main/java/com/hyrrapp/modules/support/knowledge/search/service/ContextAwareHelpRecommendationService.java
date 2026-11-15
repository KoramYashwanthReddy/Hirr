package com.hyrrapp.modules.support.knowledge.search.service;

import com.hyrrapp.modules.support.knowledge.search.dto.*;

public interface ContextAwareHelpRecommendationService {

    ContextualRecommendationResponse recommendHelpArticles(
            ContextualRecommendationRequest request,
            String userId,
            String userRole,
            String companyId
    );

    RecommendationFeedbackResponse submitFeedback(
            SubmitRecommendationFeedbackRequest request,
            String userId,
            String userRole,
            String companyId
    );

    KnowledgeSearchMetricsResponse getSearchMetrics();
}

