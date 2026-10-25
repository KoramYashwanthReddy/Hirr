package com.hyrrapp.common.tenant;

import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * Immutable descriptor representing the verified tenant context for the current request.
 * Contains the canonical tenant identifier (Company ID), company-scoped role,
 * and authenticated actor metadata.
 */
@Getter
@Builder
@AllArgsConstructor
public class TenantContextDescriptor {

    /** Canonical tenant identifier (Company ID) */
    private final Long tenantId;

    /** Domain or company name */
    private final String tenantName;

    /** Canonical user identifier */
    private final Long userId;

    /** Authenticated user email */
    private final String userEmail;

    /** Verified tenant-scoped role within this specific company */
    private final CompanyRole tenantRole;

    /** True if user has global platform administrative rights (ADMIN or SUPER_ADMIN) */
    private final boolean globalAdmin;

    /** True if this tenant was explicitly specified in request parameters or path */
    private final boolean explicitTenantRequest;
}
