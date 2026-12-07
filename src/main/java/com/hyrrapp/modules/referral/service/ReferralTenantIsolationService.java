package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.CompanyReferralPolicyEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.function.Supplier;

/**
 * Authoritative service for Module 06: Multi-Tenant Referral Isolation & Database Security Enforcement.
 * Enforces server-side tenant context resolution, repository-scoped queries, cross-entity relational
 * tenant integrity, atomic bulk verification, background task context isolation, and PostgreSQL RLS binding.
 */
public interface ReferralTenantIsolationService {

    ReferralTenantIsolationOverviewDto getIsolationOverview();

    List<ReferralTableOwnershipDto> getTableOwnershipMatrix();

    ReferralDatabaseSecurityStatusDto getDatabaseSecurityStatus();

    TenantContextDescriptor resolveTrustedTenantContext(Authentication authentication, Long requestedCompanyId);

    TenantContextDescriptor resolveTrustedPlatformContext(Authentication authentication);

    ReferralTenantContextVerificationResultDto verifyTenantContext(
            Authentication authentication,
            ReferralTenantContextVerificationRequest request);

    ReferralTenantIsolationSimulationResultDto simulateIsolationBoundary(
            Authentication authentication,
            ReferralTenantIsolationSimulationRequest request);

    void validateCrossEntityTenantIntegrity(
            Long targetCompanyId,
            Long campaignId,
            Long referralLinkId,
            Long jobId,
            Long jobApplicationId,
            Long submissionId);

    CompanyReferralPolicyEntity getCompanyPolicyScoped(Authentication authentication, Long companyId);

    CompanyReferralPolicyEntity upsertCompanyPolicyScoped(
            Authentication authentication,
            Long companyId,
            CompanyReferralPolicyEntity policyPayload);

    ReferralCampaignEntity createCampaignScoped(
            Authentication authentication,
            Long companyId,
            ReferralCampaignEntity campaignPayload);

    ReferralCampaignEntity getCampaignScoped(
            Authentication authentication,
            Long companyId,
            Long campaignId);

    ReferralCampaignEntity updateCampaignScoped(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            ReferralCampaignEntity updatePayload);

    Page<ReferralCampaignEntity> listCampaignsScoped(
            Authentication authentication,
            Long companyId,
            Pageable pageable);

    List<ReferralCampaignEntity> bulkLoadCampaignsScoped(
            Authentication authentication,
            Long companyId,
            List<Long> campaignIds);

    <T> T executeInValidatedTenantContext(Long companyId, Long actorUserId, Supplier<T> task);

    void validateBackgroundEventTenantPayload(Long eventCompanyId, Long campaignId, Long submissionId);
}

