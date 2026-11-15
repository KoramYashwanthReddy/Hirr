package com.hyrrapp.modules.support.trustsafety.recruitment.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.CreateRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ExecuteRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RecommendationResponse;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ReviewRecommendationRequest;

import java.util.List;

public interface ProtectiveActionService {

    RecommendationResponse createRecommendation(Long investigationId, CreateRecommendationRequest request, UserPrincipal principal);

    List<RecommendationResponse> getRecommendationsByInvestigationId(Long investigationId, UserPrincipal principal);

    RecommendationResponse submitRecommendationForReview(Long investigationId, Long recommendationId, UserPrincipal principal);

    RecommendationResponse reviewRecommendation(Long investigationId, Long recommendationId, ReviewRecommendationRequest request, UserPrincipal principal);

    RecommendationResponse executeRecommendation(Long investigationId, Long recommendationId, ExecuteRecommendationRequest request, UserPrincipal principal);
}

