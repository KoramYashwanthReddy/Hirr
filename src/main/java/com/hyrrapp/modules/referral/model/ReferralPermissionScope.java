package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Authorization boundary scopes for the HirrApp Enterprise Referral Subsystem (Module 05).
 * Distinguishes platform-wide privileges, company-tenant membership privileges,
 * personal resource-ownership privileges, and baseline authenticated access.
 */
@Getter
@RequiredArgsConstructor
public enum ReferralPermissionScope {

    PLATFORM(
            "Platform-Wide",
            "Restricted exclusively to global HirrApp platform roles (SUPER_ADMIN, ADMIN). Company-scoped roles never satisfy platform scope."
    ),

    COMPANY(
            "Company-Scoped",
            "Requires verified ACTIVE CompanyMember membership and an authorized CompanyRole within the target non-suspended company tenant."
    ),

    PERSONAL(
            "Personal Resource Ownership",
            "Requires authenticated user identity matching the target resource owner (referrerUserId == principal.id), or explicit company/platform oversight."
    ),

    AUTHENTICATED(
            "Authenticated Baseline",
            "Available to any authenticated, enabled HirrApp user account."
    );

    private final String displayName;
    private final String boundaryRule;
}

