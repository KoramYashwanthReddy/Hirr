package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.CompanyActiveContextResponse;
import com.hyrrapp.modules.company.dto.TeamMemberResponse;

import java.util.List;

public interface CompanyContextService {

    /**
     * Resolves and returns the current validated active company context for the authenticated user.
     * If a saved preference exists and is valid, it is returned.
     * If the preference is invalid or missing, it recovers deterministically to an eligible active membership
     * and updates the saved preference.
     * If the user has zero eligible memberships, returns hasEligibleMemberships = false without error.
     */
    CompanyActiveContextResponse getActiveCompanyContext(User currentUser);

    /**
     * Switches the active company context for the user to targetCompanyId after verifying
     * that the user has an ACTIVE membership in that company and that the company is operational.
     * Updates the persistent preference in user_preferences.
     * Invalidates user dashboard caches to prevent stale data cross-contamination.
     */
    CompanyActiveContextResponse switchActiveCompanyContext(User currentUser, Long targetCompanyId);

    /**
     * Retrieves all company memberships for the user with enhanced metadata including
     * company logo, status, workspace eligibility, and active context indicator.
     */
    List<TeamMemberResponse> getMyMemberships(User currentUser);

    /**
     * Clears any active company preference for the user.
     */
    void clearActiveCompanyContext(User currentUser);
}
