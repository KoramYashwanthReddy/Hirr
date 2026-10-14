package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.dto.VerificationArchitectureOverviewDto;
import com.hyrrapp.modules.company.dto.VerificationStageCatalogDto;
import com.hyrrapp.modules.company.entity.CompanyRole;

import java.util.List;

public interface CompanyAccessPolicyService {

    /**
     * Evaluates authoritative access policy and pre-approval restrictions for a company and user.
     */
    CompanyAccessPolicyDto evaluateCompanyAccess(Long companyId, String userEmail);

    /**
     * Evaluates access policy for current user based on their associated company.
     */
    CompanyAccessPolicyDto evaluateCurrentCompanyAccess(String userEmail);

    /**
     * Evaluates hypothetical policy rules for simulation and architectural exploration in the UI.
     */
    CompanyAccessPolicyDto evaluatePolicyForStatus(String verificationStatus, String memberRole);

    /**
     * Enforces that recruitment capabilities (such as job postings and offers) require an APPROVED company.
     * Throws BadRequestException or UnauthorizedException if unapproved.
     */
    void enforceRecruitmentAccess(Long companyId);

    /**
     * Enforces the authoritative company gate for a protected recruiting capability.
     * The check is deliberately server-side and must be performed at the service boundary.
     */
    void enforceRecruitmentAccess(Long companyId, String capability);

    /** Validates the authenticated actor's active membership and company-scoped role. */
    void enforceCompanyMembership(Long companyId, CompanyRole... allowedRoles);

    /**
     * Enforces that the user has authorized access to the company's verification portal resources.
     */
    void enforceVerificationAccess(Long companyId, String userEmail);

    /**
     * Enforces active company membership and recruitment approval for a specific user and capability.
     */
    void enforceRecruitmentAccess(Long companyId, String userEmail, String capability);

    /**
     * Retrieves the authoritative Module 1 architecture overview, audit state, and domain health.
     */
    VerificationArchitectureOverviewDto getArchitectureOverview();

    /**
     * Retrieves the canonical 6-stage progressive verification catalog.
     */
    List<VerificationStageCatalogDto> getStageCatalog();
}
