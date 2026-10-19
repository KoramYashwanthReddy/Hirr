package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyProfileResponse;
import com.hyrrapp.modules.company.dto.UpdateCompanyProfileRequest;

public interface CompanyProfileService {

    /**
     * Resolves and returns the canonical company profile for the authenticated user's active company membership.
     */
    CompanyProfileResponse getMyCompanyProfile(UserPrincipal principal);

    /**
     * Retrieves the canonical company profile for a specified company ID, enforcing company membership access policy.
     */
    CompanyProfileResponse getCompanyProfile(Long companyId, UserPrincipal principal);

    /**
     * Updates supported canonical organization profile fields, enforcing company owner or admin permissions.
     */
    CompanyProfileResponse updateCompanyProfile(Long companyId, UpdateCompanyProfileRequest req, UserPrincipal principal);
}
