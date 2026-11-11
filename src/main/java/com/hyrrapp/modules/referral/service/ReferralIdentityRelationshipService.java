package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.EvaluateIdentityRequest;
import com.hyrrapp.modules.referral.dto.ReferralIdentityEvaluationDto;
import com.hyrrapp.modules.referral.dto.ReferralIdentityFindingDto;
import com.hyrrapp.modules.referral.dto.ReferralIdentitySummaryDto;
import com.hyrrapp.modules.referral.model.IdentityRelationshipType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service contract for Module 20: Self-Referral Detection & Identity Relationship Validation.
 * Provides deterministic participant identity comparison, verified evidence validation,
 * explainable finding persistence, and Module 19 risk engine integration.
 */
public interface ReferralIdentityRelationshipService {

    ReferralIdentityEvaluationDto evaluateIdentityRelationship(
            Authentication authentication,
            Long companyId,
            Long referralId,
            EvaluateIdentityRequest request);

    ReferralIdentityEvaluationDto getLatestEvaluation(
            Authentication authentication,
            Long companyId,
            Long referralId);

    Page<ReferralIdentityFindingDto> getIdentityFindings(
            Authentication authentication,
            Long companyId,
            Long referralId,
            Pageable pageable);

    Page<ReferralIdentityFindingDto> getAdminIdentityFindings(
            Authentication authentication,
            Long companyId,
            IdentityRelationshipType relationshipType,
            Pageable pageable);

    ReferralIdentitySummaryDto getCompanyIdentitySummary(
            Authentication authentication,
            Long companyId);
}

