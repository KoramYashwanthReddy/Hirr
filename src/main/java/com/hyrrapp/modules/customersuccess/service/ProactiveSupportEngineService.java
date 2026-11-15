package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProactiveSupportEngineService {
    List<ProactiveRuleDto> listRules();
    ProactiveRuleDto getRule(String ruleId);
    ProactiveRuleDto createRule(CreateProactiveRuleRequest request, UserPrincipal principal);
    ProactiveRuleDto updateRule(String ruleId, UpdateProactiveRuleRequest request, UserPrincipal principal);
    List<ProactiveRecommendationDto> evaluateCompany(Long companyId);
    AdoptionEvaluationRunDto runScheduledEvaluation();
    Page<ProactiveRecommendationDto> searchRecommendations(String query, String status, String severity, Long companyId, Long ownerId, Pageable pageable);
    ProactiveRecommendationDto getRecommendation(String recommendationId);
    ProactiveRecommendationDto updateRecommendation(String recommendationId, UpdateRecommendationStatusRequest request, UserPrincipal principal);
    OnboardingDashboardMetricsDto getDashboardMetrics();
}

