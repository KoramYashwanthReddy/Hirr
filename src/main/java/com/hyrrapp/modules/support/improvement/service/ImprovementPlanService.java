package com.hyrrapp.modules.support.improvement.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.CreatePlanRequest;
import com.hyrrapp.modules.support.improvement.dto.ImprovementPlanDto;
import com.hyrrapp.modules.support.improvement.dto.UpdatePlanRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ImprovementPlanService {

    ImprovementPlanDto createPlan(CreatePlanRequest request, UserPrincipal principal);

    ImprovementPlanDto getPlan(String planId);

    ImprovementPlanDto updatePlan(String planId, UpdatePlanRequest request, UserPrincipal principal);

    ImprovementPlanDto submitPlan(String planId, UserPrincipal principal);

    ImprovementPlanDto approvePlan(String planId, UserPrincipal principal);

    ImprovementPlanDto rejectPlan(String planId, String reason, UserPrincipal principal);

    ImprovementPlanDto activatePlan(String planId, UserPrincipal principal);

    ImprovementPlanDto holdPlan(String planId, String reason, UserPrincipal principal);

    ImprovementPlanDto resumePlan(String planId, UserPrincipal principal);

    ImprovementPlanDto cancelPlan(String planId, String reason, UserPrincipal principal);

    ImprovementPlanDto completePlan(String planId, String completionSummary, String overallOutcome, UserPrincipal principal);

    Page<ImprovementPlanDto> searchPlans(String companyId, String status, String planType, Long targetAgentId, Pageable pageable);
}

