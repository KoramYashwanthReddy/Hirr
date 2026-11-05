package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.policy.dto.PolicyEvaluationResult;
import com.hyrrapp.modules.billing.policy.enums.PolicyDecisionOutcome;
import com.hyrrapp.modules.billing.policy.service.SubscriptionAwarePolicyService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recommendation.dto.CandidateNextActionDto;
import com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.HiringActionFilterRequest;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateCareerInsightsService;
import com.hyrrapp.modules.recommendation.service.HiringActionRecommendationService;
import com.hyrrapp.modules.recommendation.service.NextBestActionEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Production implementation of NextBestActionEngine (Module 31).
 * Seamlessly integrates candidate next actions with recruiter hiring actions,
 * strictly bounded by Module 30 subscription-aware entitlement policies.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NextBestActionEngineImpl implements NextBestActionEngine {

    private final CandidateCareerInsightsService candidateInsightsService;
    private final HiringActionRecommendationService hiringActionService;
    private final RecommendationSecurityValidator securityValidator;
    private final CompanyMemberRepository companyMemberRepository;
    private final ObjectProvider<SubscriptionAwarePolicyService> policyServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public List<CandidateNextActionDto> getCandidateNextActions(UserPrincipal principal) {
        securityValidator.assertUserNotAdmin(principal);
        return candidateInsightsService.getCandidateNextActions(principal.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<HiringActionRecommendationDto> getRecruiterNextActions(
            UserPrincipal principal,
            HiringActionFilterRequest filter
    ) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access recruiter next actions");
        }

        // 1. Resolve Recruiter Company
        Long companyId = null;
        if (principal.getRole() != Role.SUPER_ADMIN) {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .toList();
            if (memberships.isEmpty()) {
                throw new AccessDeniedException("Recruiter must be an active member of a company to access hiring actions");
            }
            companyId = memberships.get(0).getCompany().getId();
        }

        // 2. Module 30 Subscription-Aware Policy Evaluation (HIRING_DECISION_WORKFLOW / APPLICATION_PIPELINE)
        SubscriptionAwarePolicyService policyService = policyServiceProvider.getIfAvailable();
        if (policyService != null && companyId != null) {
            String correlationId = UUID.randomUUID().toString();
            PolicyEvaluationResult evaluation = policyService.evaluateRecommendationEligibility(
                    companyId,
                    "HIRING_DECISION_WORKFLOW",
                    principal.getId(),
                    correlationId
            );

            if (evaluation != null && !evaluation.isAllowed()) {
                log.warn("Recruiter next actions denied for company {}: outcome={}, reason={}",
                        companyId, evaluation.getDecisionOutcome(), evaluation.getReasonMessage());

                if (evaluation.getDecisionOutcome() == PolicyDecisionOutcome.DENIED_SUBSCRIPTION_INACTIVE) {
                    throw new AccessDeniedException("Recruiter recommendations disabled: company subscription is inactive (" + evaluation.getReasonMessage() + ")");
                }
                if (evaluation.getDecisionOutcome() == PolicyDecisionOutcome.DENIED_FEATURE_NOT_ENTITLED) {
                    throw new AccessDeniedException("Recruiter recommendations feature is not entitled under company's current subscription plan (" + evaluation.getReasonMessage() + ")");
                }
                if (evaluation.getDecisionOutcome() == PolicyDecisionOutcome.DENIED_COMPANY_OVERRIDE) {
                    throw new AccessDeniedException("Recruiter recommendations disabled by company administrative policy override.");
                }
                throw new AccessDeniedException("Recruiter recommendations access denied: " + evaluation.getReasonMessage());
            }
        }

        // 3. Delegate to canonical hiring action service
        return hiringActionService.getRecommendedHiringActions(principal, filter);
    }
}

