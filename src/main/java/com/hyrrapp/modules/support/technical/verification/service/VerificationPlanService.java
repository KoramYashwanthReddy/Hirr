package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.verification.dto.*;

import java.util.List;

public interface VerificationPlanService {

    VerificationPlanResponse createPlan(Long resolutionId, CreateVerificationPlanRequest request, UserPrincipal principal);

    VerificationPlanResponse getPlanById(Long planId);

    VerificationPlanResponse getActivePlanForResolution(Long resolutionId);

    VerificationPlanResponse updatePlanStatus(Long planId, String status, UserPrincipal principal);

    VerificationCriterionResponse addCriterion(Long planId, CreateVerificationCriterionRequest request, UserPrincipal principal);

    VerificationCriterionResponse updateCriterion(Long planId, String criterionReference, UpdateVerificationCriterionRequest request, UserPrincipal principal);

    List<VerificationCriterionResponse> getCriteria(Long planId);

    void recalculatePlanAndResolutionMetrics(Long planId);
}

