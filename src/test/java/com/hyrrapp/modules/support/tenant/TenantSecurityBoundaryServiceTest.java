package com.hyrrapp.modules.support.tenant;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.dto.*;
import com.hyrrapp.modules.support.tenant.service.impl.TenantSecurityBoundaryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class TenantSecurityBoundaryServiceTest {

    @Mock
    private TenantAuthorizationService tenantAuthorizationService;

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @Mock
    private SupportTeamService supportTeamService;

    @InjectMocks
    private TenantSecurityBoundaryServiceImpl boundaryService;

    @BeforeEach
    void setUp() {
        lenient().when(supportAuthorizationService.hasPermission(anyLong(), anyString())).thenReturn(false);
        boundaryService.init();
    }

    @Test
    @DisplayName("Test 1: Initialization loads tenant policies, contracts, and summary metrics")
    void testInitializationAndSummaryMetrics() {
        TenantIsolationSummaryDto summary = boundaryService.getSummary();
        assertThat(summary).isNotNull();
        assertThat(summary.getBoundaryStatus()).isEqualTo("STRICT_ISOLATION_ACTIVE");
        assertThat(summary.getTotalPolicies()).isGreaterThanOrEqualTo(5);
        assertThat(summary.getActivePolicies()).isGreaterThanOrEqualTo(5);
        assertThat(summary.getTotalContracts()).isGreaterThanOrEqualTo(4);
        assertThat(summary.getSecurityGuarantees()).isNotEmpty();
        assertThat(summary.getTenantSecurityModel()).containsKey("antiIdorGuarantee");
    }

    @Test
    @DisplayName("Test 2: Retrieve registered tenant security policies")
    void testPolicyCatalogRetrieval() {
        List<TenantSecurityPolicyDto> policies = boundaryService.getPolicies();
        assertThat(policies).isNotEmpty();

        Optional<TenantSecurityPolicyDto> idorPolicy = boundaryService.getPolicyById("POL-TEN-ANTI-IDOR");
        assertThat(idorPolicy).isPresent();
        assertThat(idorPolicy.get().getEnforcementMode()).isEqualTo("STRICT_ENFORCE");
        assertThat(idorPolicy.get().isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Test 3: Retrieve cross-service authorization contracts")
    void testCrossServiceContractsRetrieval() {
        List<CrossServiceContractDto> contracts = boundaryService.getContracts();
        assertThat(contracts).isNotEmpty();

        Optional<CrossServiceContractDto> companyContract = boundaryService.getContractById("CSC-SUPPORT-TO-COMPANY");
        assertThat(companyContract).isPresent();
        assertThat(companyContract.get().getCallerService()).isEqualTo("SUPPORT_SERVICE");
        assertThat(companyContract.get().getTargetService()).isEqualTo("COMPANY_IDENTITY_SERVICE");
        assertThat(companyContract.get().getAllowedOperations()).contains("company.membership.verify");
    }

    @Test
    @DisplayName("Test 4: Verify boundary for valid same-tenant request returns ALLOWED")
    void testVerifyBoundary_SameTenant_Allowed() {
        TenantBoundaryVerificationRequest request = TenantBoundaryVerificationRequest.builder()
                .scenarioName("Valid Same-Tenant Team Inspection")
                .actorUserId(4L)
                .actorCompanyId("COMP-ACME-CORP")
                .targetCompanyId("COMP-ACME-CORP")
                .resourceType("SUPPORT_TEAM")
                .resourceId("STM-ENTERPRISE-ACME")
                .operation("team.read")
                .callerService("WEB_GATEWAY")
                .build();

        TenantBoundaryVerificationResult result = boundaryService.verifyBoundary(
                request, 4L, "agent.triage@hyrrapp.com", "127.0.0.1");

        assertThat(result.isAllowed()).isTrue();
        assertThat(result.getDecision()).isEqualTo("ALLOWED");
        assertThat(result.getResourceOwnershipStatus()).isEqualTo("VERIFIED_SAME_TENANT");
        assertThat(result.getVerifiedTenantScope()).isEqualTo("COMP-ACME-CORP");
    }

    @Test
    @DisplayName("Test 5: Cross-tenant IDOR attack attempt is intercepted and blocked")
    void testVerifyBoundary_CrossTenantIDOR_Blocked() {
        TenantBoundaryVerificationRequest request = TenantBoundaryVerificationRequest.builder()
                .scenarioName("Cross-Tenant IDOR Attempt")
                .actorUserId(4L)
                .actorCompanyId("COMP-ACME-CORP")
                .targetCompanyId("COMP-BETA-INC") // Cross-tenant target!
                .resourceType("SUPPORT_TEAM")
                .resourceId("STM-ENTERPRISE-BETA")
                .operation("team.read")
                .callerService("WEB_GATEWAY")
                .build();

        TenantBoundaryVerificationResult result = boundaryService.verifyBoundary(
                request, 4L, "agent.triage@hyrrapp.com", "127.0.0.1");

        assertThat(result.isAllowed()).isFalse();
        assertThat(result.getDecision()).isEqualTo("DENIED");
        assertThat(result.getViolationReason()).isEqualTo("CROSS_TENANT_IDOR_BLOCKED");
        assertThat(result.getResourceOwnershipStatus()).isEqualTo("CROSS_TENANT_MISMATCH");

        // Verify audit record created
        List<TenantBoundaryAuditDto> audits = boundaryService.getAudits("COMP-BETA-INC", "DENIED");
        assertThat(audits).anyMatch(a -> "CROSS_TENANT_IDOR_BLOCKED".equals(a.getViolationReason()));
    }

    @Test
    @DisplayName("Test 6: Missing tenant context on company-scoped protected operation is rejected")
    void testVerifyBoundary_MissingTenantContext_Rejected() {
        TenantBoundaryVerificationRequest request = TenantBoundaryVerificationRequest.builder()
                .scenarioName("Missing Tenant Scope")
                .actorUserId(3L)
                .actorCompanyId(null) // Missing tenant scope!
                .targetCompanyId("COMP-ACME-CORP")
                .resourceType("BILLING_REFUND")
                .resourceId("REF-9921")
                .operation("billing.refund.initiate")
                .callerService("WEB_GATEWAY")
                .build();

        TenantBoundaryVerificationResult result = boundaryService.verifyBoundary(
                request, 3L, "user.3@example.com", "127.0.0.1");

        assertThat(result.isAllowed()).isFalse();
        assertThat(result.getDecision()).isEqualTo("DENIED");
        assertThat(result.getViolationReason()).isEqualTo("MISSING_TENANT_CONTEXT");
    }

    @Test
    @DisplayName("Test 7: Platform administrator cross-tenant inspection allowed with audited scope")
    void testVerifyBoundary_PlatformAdminOverride_AllowedWithAuditedScope() {
        lenient().when(supportAuthorizationService.hasPermission(2L, "PERM-ADMIN-ACCESS")).thenReturn(true);

        TenantBoundaryVerificationRequest request = TenantBoundaryVerificationRequest.builder()
                .scenarioName("Admin Cross-Tenant Audit")
                .actorUserId(2L)
                .actorCompanyId("GLOBAL")
                .targetCompanyId("COMP-BETA-INC")
                .resourceType("CUSTOMER_CHALLENGE")
                .resourceId("CHL-BOOT-102")
                .operation("challenge.read")
                .callerService("SUPPORT_SERVICE")
                .build();

        TenantBoundaryVerificationResult result = boundaryService.verifyBoundary(
                request, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        assertThat(result.isAllowed()).isTrue();
        assertThat(result.getDecision()).isEqualTo("ALLOWED");
        assertThat(result.getVerifiedTenantScope()).isEqualTo("GLOBAL_ADMIN_OVERRIDE");
    }

    @Test
    @DisplayName("Test 8: Cross-service call under authorized contract succeeds")
    void testExecuteCrossServiceCall_AuthorizedContract_Success() {
        CrossServiceCallRequest request = CrossServiceCallRequest.builder()
                .callerService("SUPPORT_SERVICE")
                .targetService("COMPANY_IDENTITY_SERVICE")
                .operation("company.membership.verify")
                .tenantId("COMP-ACME-CORP")
                .actingUserId(2L)
                .serviceSecretToken("HYRRAPP-INTERNAL-SRV-SECRET")
                .payload(Map.of("targetUser", 4L))
                .build();

        CrossServiceCallResult result = boundaryService.executeCrossServiceCall(request, "127.0.0.1");

        assertThat(result.isAuthorized()).isTrue();
        assertThat(result.getContractId()).isEqualTo("CSC-SUPPORT-TO-COMPANY");
        assertThat(result.getStatusMessage()).contains("authorized under contract");
    }

    @Test
    @DisplayName("Test 9: Cross-service call with unauthorized caller service is rejected")
    void testExecuteCrossServiceCall_UnauthorizedCaller_Rejected() {
        CrossServiceCallRequest request = CrossServiceCallRequest.builder()
                .callerService("ROGUE_CALLER_SERVICE")
                .targetService("COMPANY_IDENTITY_SERVICE")
                .operation("company.membership.verify")
                .tenantId("COMP-ACME-CORP")
                .build();

        CrossServiceCallResult result = boundaryService.executeCrossServiceCall(request, "127.0.0.1");

        assertThat(result.isAuthorized()).isFalse();
        assertThat(result.getStatusMessage()).contains("No active authorization contract");
    }

    @Test
    @DisplayName("Test 10: assertBelongsToAuthorizedTenant throws ResourceNotFoundException on mismatch and cache key generation enforces tenant prefix")
    void testAssertBelongsToTenant_AndTenantCacheKeyGeneration() {
        // IDOR assertion test: Scope COMP-ACME-CORP cannot access COMP-BETA-INC resource
        assertThatThrownBy(() -> boundaryService.assertBelongsToAuthorizedTenant(
                "COMP-BETA-INC", "SUPPORT_TEAM", "STM-ENTERPRISE-BETA", 4L, "COMP-ACME-CORP"))
                .isInstanceOf(ResourceNotFoundException.class);

        // Same-tenant assertion test: does not throw
        boundaryService.assertBelongsToAuthorizedTenant(
                "COMP-ACME-CORP", "SUPPORT_TEAM", "STM-ENTERPRISE-ACME", 4L, "COMP-ACME-CORP");

        // Cache key tenant namespacing test
        String key = boundaryService.generateTenantCacheKey("support", "COMP-ACME-CORP", "team:101");
        assertThat(key).isEqualTo("support:tenant:COMP-ACME-CORP:team:101");

        String globalKey = boundaryService.generateTenantCacheKey("support", null, "policies");
        assertThat(globalKey).isEqualTo("support:tenant:GLOBAL:policies");
    }
}

