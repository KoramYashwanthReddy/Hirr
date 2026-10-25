package com.hyrrapp.modules.billing.matrix;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.company.entity.CompanyRole;

import java.util.List;
import java.util.Optional;

/**
 * Service contract for the Canonical Feature-Entitlement Matrix across all roles and tiers.
 */
public interface FeatureEntitlementMatrixService {

    /**
     * Returns the full canonical feature matrix.
     */
    List<FeatureMatrixItemDto> getAllMatrixEntries();

    /**
     * Looks up a specific feature matrix entry by feature code.
     */
    Optional<FeatureMatrixItemDto> getMatrixEntry(String featureCode);

    /**
     * Returns all feature matrix entries filtered by target audience.
     */
    List<FeatureMatrixItemDto> getEntriesByAudience(PlanAudience audience);

    /**
     * Returns features permitted for a specific role and plan tier.
     */
    List<FeatureMatrixItemDto> getEntriesForRoleAndTier(Role role, CompanyRole companyRole, String planCode);

    /**
     * Executes the authoritative 4-tier access evaluation:
     * 1. Identity Authentication & Account Enabled
     * 2. Role Permissions (Global Role or Company-Scoped Role)
     * 3. Resource Authorization (Company Membership or Resource Ownership)
     * 4. Subscription Entitlement & Quota limits
     */
    FeatureAccessEvaluationDto evaluateAccess(
            User caller,
            String featureCode,
            Long companyId,
            Long resourceOwnerId,
            Long currentUsage
    );

    /**
     * Evaluates access for the currently authenticated Spring Security principal.
     */
    FeatureAccessEvaluationDto evaluateAccessForCurrentPrincipal(
            String featureCode,
            Long companyId,
            Long resourceOwnerId,
            Long currentUsage
    );
}
