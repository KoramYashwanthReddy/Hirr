package com.hyrrapp.modules.support.tenant.service;

import com.hyrrapp.modules.support.tenant.dto.*;

import java.util.List;
import java.util.Optional;

public interface TenantSecurityBoundaryService {

    TenantIsolationSummaryDto getSummary();

    List<TenantSecurityPolicyDto> getPolicies();

    Optional<TenantSecurityPolicyDto> getPolicyById(String policyId);

    List<CrossServiceContractDto> getContracts();

    Optional<CrossServiceContractDto> getContractById(String contractId);

    List<TenantBoundaryAuditDto> getAudits(String targetTenantId, String result);

    TenantBoundaryVerificationResult verifyBoundary(TenantBoundaryVerificationRequest request, Long callerUserId, String callerEmail, String clientIp);

    CrossServiceCallResult executeCrossServiceCall(CrossServiceCallRequest request, String clientIp);

    void assertBelongsToAuthorizedTenant(String resourceCompanyId, String resourceType, String resourceId, Long actorUserId, String actorCompanyScope);

    String generateTenantCacheKey(String domain, String tenantId, String resourceKey);

    List<CompanyTenantScopeDto> getKnownTenantScopes();
}

