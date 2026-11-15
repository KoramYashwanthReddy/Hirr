package com.hyrrapp.common.tenant.isolation.service;

import com.hyrrapp.common.tenant.isolation.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;

public interface EnterpriseTenantIsolationService {
    TenantSecurityCatalogDto getCatalog();
    TenantSecuritySummaryDto getSummary();
    List<TenantSecurityPolicyDto> getPolicies();
    TenantAccessValidationResultDto validateTenantAccess(ValidateTenantAccessRequest request, UserPrincipal principal);
    TenantCrossCompanyAuthDto grantCrossCompanyAccess(CreateCrossCompanyAuthRequest request, String approver);
    TenantCrossCompanyAuthDto revokeCrossCompanyAccess(String authId, String revoker);
    List<TenantCrossCompanyAuthDto> getActiveCrossCompanyGrants(Long targetCompanyId);
    List<TenantSecurityAuditLedgerDto> getAuditLedger();
    void assertTenantAccess(Long resourceCompanyId, String resourceType, Object resourceId, UserPrincipal principal);
    void assertNestedTenantAccess(Long childCompanyId, Long parentCompanyId, String childType, Object childId, String parentType, Object parentId, UserPrincipal principal);
}

