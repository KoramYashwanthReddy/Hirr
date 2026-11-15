package com.hyrrapp.modules.support.trustsafety.evidence.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.*;

import java.util.List;

public interface AuthorizedEnforcementService {

    EnforcementActionResponse createRecommendation(Long investigationId, CreateEnforcementRecommendationRequest request, UserPrincipal principal);

    List<EnforcementActionResponse> getRecommendationsByInvestigationId(Long investigationId, UserPrincipal principal);

    List<EnforcementActionResponse> getRecommendationsByStatus(String status, UserPrincipal principal);

    EnforcementActionResponse getRecommendationById(Long actionId, UserPrincipal principal);

    EnforcementActionResponse reviewRecommendation(Long actionId, ReviewEnforcementRecommendationRequest request, UserPrincipal principal);

    EnforcementActionResponse executeAction(Long actionId, ExecuteEnforcementActionRequest request, UserPrincipal principal);
}

