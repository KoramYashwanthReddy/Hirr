package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.*;

/**
 * Enterprise service coordinating Company and Tenant identity, operational lifecycle,
 * final-owner invariants, profile management, and outbox event publishing.
 */
public interface CompanyTenantService {

    /**
     * Retrieves the authoritative Company and Tenant descriptor.
     *
     * @param companyId Canonical company / tenant identifier
     * @return Complete tenant descriptor
     */
    CompanyTenantDetailsResponse getTenantDetails(Long companyId);

    /**
     * Updates permitted company profile attributes, invalidates Redis caches,
     * and publishes a COMPANY_PROFILE_UPDATED outbox event.
     *
     * @param companyId Canonical company identifier
     * @param request Validated profile fields
     * @param actorEmail Authenticated operator or member email
     * @return Updated company tenant descriptor
     */
    CompanyTenantDetailsResponse updateCompanyProfile(Long companyId, UpdateCompanyProfileRequest request, String actorEmail);

    /**
     * Transitions company operational lifecycle (ACTIVE, SUSPENDED, DEACTIVATED).
     *
     * @param companyId Canonical company identifier
     * @param request Target status, mandatory reason, and administrative notes
     * @param actorEmail Platform administrator or authorized operator email
     * @return Updated company tenant descriptor
     */
    CompanyTenantDetailsResponse updateLifecycleStatus(Long companyId, CompanyLifecycleTransitionRequest request, String actorEmail);

    /**
     * Activates a pending or suspended company.
     */
    CompanyTenantDetailsResponse activateCompany(Long companyId, String reason, String actorEmail);

    /**
     * Suspends an active company, blocking non-admin tenant access.
     */
    CompanyTenantDetailsResponse suspendCompany(Long companyId, String reason, String actorEmail);

    /**
     * Deactivates a company while strictly preserving historical jobs, applications, and financial records.
     */
    CompanyTenantDetailsResponse deactivateCompany(Long companyId, String reason, String actorEmail);

    /**
     * Restores a deactivated company back to ACTIVE status.
     */
    CompanyTenantDetailsResponse restoreCompany(Long companyId, String reason, String actorEmail);

    /**
     * Enforces the invariant that every active company must retain at least one active owner.
     * Throws IllegalStateException if the specified member is the sole active owner.
     *
     * @param companyId Canonical company identifier
     * @param memberId Target membership identifier
     */
    void validateFinalOwnerProtection(Long companyId, Long memberId);

    /**
     * Checks if a member can be safely removed or demoted without violating the final-owner invariant.
     */
    boolean canRemoveMember(Long companyId, Long memberId);

    /**
     * Executes atomic direct ownership transfer between the current owner and an active member.
     *
     * @param companyId Canonical company identifier
     * @param proposedOwnerUserId Active member user ID being promoted to COMPANY_OWNER
     * @param actorEmail Current owner or platform administrator email
     * @return Direct transfer response
     */
    OwnershipTransferResponse directOwnershipTransfer(Long companyId, Long proposedOwnerUserId, String actorEmail);
}
