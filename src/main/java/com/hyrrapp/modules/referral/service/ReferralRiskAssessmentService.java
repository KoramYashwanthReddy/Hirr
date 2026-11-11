package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.RiskRuleCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Authoritative service for Module 19: Referral Risk Scoring & Explainable Fraud Assessment Engine.
 * Produces deterministic, explainable fraud risk assessments based on authoritative referral evidence,
 * attribution conflicts, campaign governance states, and activity patterns.
 */
public interface ReferralRiskAssessmentService {

    /**
     * Executes an explainable fraud risk assessment for a specific referral.
     */
    ReferralRiskAssessmentDto assessReferralRisk(
            Authentication authentication,
            Long companyId,
            Long referralId,
            AssessReferralRiskRequest request
    );

    /**
     * Retrieves the latest completed risk assessment for a referral.
     */
    ReferralRiskAssessmentDto getLatestAssessment(
            Authentication authentication,
            Long companyId,
            Long referralId
    );

    /**
     * Retrieves the historical progression of risk assessments for a referral.
     */
    Page<ReferralRiskAssessmentDto> getAssessmentHistory(
            Authentication authentication,
            Long companyId,
            Long referralId,
            Pageable pageable
    );

    /**
     * Retrieves full assessment details and matched findings by assessment ID.
     */
    ReferralRiskAssessmentDto getAssessmentDetails(
            Authentication authentication,
            Long companyId,
            Long assessmentId
    );

    /**
     * Retrieves aggregate referral risk telemetry and category distributions for a company tenant.
     */
    ReferralRiskSummaryDto getCompanyRiskSummary(
            Authentication authentication,
            Long companyId
    );

    /**
     * Lists active or all configurable risk rules across rule categories.
     */
    List<ReferralRiskRuleDto> getRiskRules(
            Authentication authentication,
            RiskRuleCategory category,
            Boolean enabledOnly
    );

    /**
     * Updates risk rule weight, severity, or active state with audit tracking.
     */
    ReferralRiskRuleDto updateRiskRule(
            Authentication authentication,
            Long ruleId,
            UpdateRiskRuleRequest request
    );
}

