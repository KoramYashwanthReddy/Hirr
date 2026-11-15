package com.hyrrapp.modules.support.tenant;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.tenant.controller.TenantSecurityBoundaryController;
import com.hyrrapp.modules.support.tenant.dto.*;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class TenantSecurityBoundaryControllerTest {

    @Mock
    private TenantSecurityBoundaryService boundaryService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TenantSecurityBoundaryController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/tenant-isolation/summary returns 200 OK with summary KPIs")
    void testGetSummary() throws Exception {
        TenantIsolationSummaryDto summary = TenantIsolationSummaryDto.builder()
                .boundaryStatus("STRICT_ISOLATION_ACTIVE")
                .totalPolicies(5)
                .activePolicies(5)
                .strictPoliciesCount(4)
                .totalContracts(4)
                .activeContracts(4)
                .totalAudits(2)
                .violationsBlockedCount(1)
                .securityGuarantees(List.of("Strict Company Tenant Isolation", "Anti-IDOR Ownership Verification"))
                .build();

        when(boundaryService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/tenant-isolation/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boundaryStatus").value("STRICT_ISOLATION_ACTIVE"))
                .andExpect(jsonPath("$.totalPolicies").value(5))
                .andExpect(jsonPath("$.violationsBlockedCount").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/support/tenant-isolation/policies returns 200 OK with policy list")
    void testGetPolicies() throws Exception {
        TenantSecurityPolicyDto policy = TenantSecurityPolicyDto.builder()
                .policyId("POL-TEN-ISOLATION-STRICT")
                .name("Strict Company Tenant Isolation")
                .domain("SUPPORT")
                .enforcementMode("STRICT_ENFORCE")
                .enabled(true)
                .build();

        when(boundaryService.getPolicies()).thenReturn(List.of(policy));

        mockMvc.perform(get("/api/v1/support/tenant-isolation/policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].policyId").value("POL-TEN-ISOLATION-STRICT"))
                .andExpect(jsonPath("$[0].enforcementMode").value("STRICT_ENFORCE"));
    }

    @Test
    @DisplayName("GET /api/v1/support/tenant-isolation/contracts returns 200 OK with cross-service contracts")
    void testGetContracts() throws Exception {
        CrossServiceContractDto contract = CrossServiceContractDto.builder()
                .contractId("CSC-SUPPORT-TO-COMPANY")
                .callerService("SUPPORT_SERVICE")
                .targetService("COMPANY_IDENTITY_SERVICE")
                .status("ACTIVE")
                .build();

        when(boundaryService.getContracts()).thenReturn(List.of(contract));

        mockMvc.perform(get("/api/v1/support/tenant-isolation/contracts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].contractId").value("CSC-SUPPORT-TO-COMPANY"))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tenant-isolation/verify returns 200 OK with boundary evaluation result")
    void testVerifyBoundary() throws Exception {
        TenantBoundaryVerificationRequest request = TenantBoundaryVerificationRequest.builder()
                .scenarioName("Valid Same-Tenant Evaluation")
                .actorUserId(4L)
                .actorCompanyId("COMP-ACME-CORP")
                .targetCompanyId("COMP-ACME-CORP")
                .resourceType("SUPPORT_TEAM")
                .resourceId("STM-ENTERPRISE-ACME")
                .operation("team.read")
                .callerService("WEB_GATEWAY")
                .build();

        TenantBoundaryVerificationResult result = TenantBoundaryVerificationResult.builder()
                .allowed(true)
                .decision("ALLOWED")
                .scenarioName("Valid Same-Tenant Evaluation")
                .message("Authorized within verified tenant scope: COMP-ACME-CORP")
                .verifiedTenantScope("COMP-ACME-CORP")
                .resourceOwnershipStatus("VERIFIED_SAME_TENANT")
                .evaluatedAt(Instant.now())
                .build();

        when(boundaryService.verifyBoundary(any(), any(), any(), any())).thenReturn(result);

        mockMvc.perform(post("/api/v1/support/tenant-isolation/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.decision").value("ALLOWED"))
                .andExpect(jsonPath("$.verifiedTenantScope").value("COMP-ACME-CORP"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tenant-isolation/cross-service/invoke returns 200 OK with execution result")
    void testExecuteCrossServiceCall() throws Exception {
        CrossServiceCallRequest request = CrossServiceCallRequest.builder()
                .callerService("SUPPORT_SERVICE")
                .targetService("COMPANY_IDENTITY_SERVICE")
                .operation("company.membership.verify")
                .tenantId("COMP-ACME-CORP")
                .actingUserId(2L)
                .serviceSecretToken("HYRRAPP-INTERNAL-SRV-SECRET")
                .build();

        CrossServiceCallResult result = CrossServiceCallResult.builder()
                .authorized(true)
                .contractId("CSC-SUPPORT-TO-COMPANY")
                .callerService("SUPPORT_SERVICE")
                .targetService("COMPANY_IDENTITY_SERVICE")
                .operation("company.membership.verify")
                .statusMessage("Cross-service call authorized under contract CSC-SUPPORT-TO-COMPANY")
                .executedAt(Instant.now())
                .build();

        when(boundaryService.executeCrossServiceCall(any(), any())).thenReturn(result);

        mockMvc.perform(post("/api/v1/support/tenant-isolation/cross-service/invoke")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(true))
                .andExpect(jsonPath("$.contractId").value("CSC-SUPPORT-TO-COMPANY"));
    }
}

