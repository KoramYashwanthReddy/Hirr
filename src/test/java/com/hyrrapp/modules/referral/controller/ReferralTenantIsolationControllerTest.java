package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 06: Referral Tenant Isolation Controller Unit & MockMvc Tests")
class ReferralTenantIsolationControllerTest {

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @InjectMocks
    private ReferralTenantIsolationController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tenant-isolation/overview returns 200 OK with isolation posture")
    void shouldReturnIsolationOverview() throws Exception {
        ReferralTenantIsolationOverviewDto overview = ReferralTenantIsolationOverviewDto.builder()
                .moduleId("MOD-06")
                .status("ENFORCED")
                .totalTablesAudited(8)
                .tenantScopedTablesCount(5)
                .platformGlobalTablesCount(3)
                .compositeForeignKeysCount(4)
                .rlsPoliciesCount(8)
                .strictFilterPathsRegistered(true)
                .failClosedGuardActive(true)
                .backgroundContextPropagationActive(true)
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(tenantIsolationService.getIsolationOverview()).thenReturn(overview);

        mockMvc.perform(get("/api/v1/referrals/tenant-isolation/overview")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ENFORCED"))
                .andExpect(jsonPath("$.data.totalTablesAudited").value(8))
                .andExpect(jsonPath("$.data.tenantScopedTablesCount").value(5))
                .andExpect(jsonPath("$.data.compositeForeignKeysCount").value(4))
                .andExpect(jsonPath("$.data.rlsPoliciesCount").value(8));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tenant-isolation/ownership-matrix returns 200 OK with 8 classified tables")
    void shouldReturnTableOwnershipMatrix() throws Exception {
        ReferralTableOwnershipDto dto = ReferralTableOwnershipDto.builder()
                .tableName("referral_campaigns")
                .entityClass("ReferralCampaignEntity")
                .ownershipCategory("COMPANY_OWNED")
                .tenantColumn("company_id")
                .rlsEnabled(true)
                .rlsPolicyNames(List.of("rls_ref_campaigns_tenant_isolation"))
                .build();

        when(tenantIsolationService.getTableOwnershipMatrix()).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/referrals/tenant-isolation/ownership-matrix")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].tableName").value("referral_campaigns"))
                .andExpect(jsonPath("$.data[0].ownershipCategory").value("COMPANY_OWNED"))
                .andExpect(jsonPath("$.data[0].rlsEnabled").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tenant-isolation/database-security returns 200 OK with RLS & composite FK telemetry")
    void shouldReturnDatabaseSecurityStatus() throws Exception {
        ReferralDatabaseSecurityStatusDto statusDto = ReferralDatabaseSecurityStatusDto.builder()
                .databaseProductName("PostgreSQL 16")
                .postgresqlEngineDetected(true)
                .rlsProtectedTablesCount(5)
                .rlsPoliciesDefinedCount(8)
                .compositeForeignKeysCount(4)
                .sessionContextVariables(List.of("hyrrapp.current_tenant_id"))
                .build();

        when(tenantIsolationService.getDatabaseSecurityStatus()).thenReturn(statusDto);

        mockMvc.perform(get("/api/v1/referrals/tenant-isolation/database-security")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.databaseProductName").value("PostgreSQL 16"))
                .andExpect(jsonPath("$.data.rlsProtectedTablesCount").value(5));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/tenant-isolation/verify-context returns 200 OK with context verification result")
    void shouldVerifyTenantContext() throws Exception {
        ReferralTenantContextVerificationRequest req = ReferralTenantContextVerificationRequest.builder()
                .requestedCompanyId(101L)
                .requestSource("HEADER_X_COMPANY_ID")
                .build();

        ReferralTenantContextVerificationResultDto result = ReferralTenantContextVerificationResultDto.builder()
                .requestedCompanyId(101L)
                .verified(true)
                .decision("ALLOWED")
                .httpStatus(200)
                .resolvedTenantId(101L)
                .resolvedCompanyRole("COMPANY_ADMIN")
                .databaseSessionContextSet(true)
                .build();

        when(tenantIsolationService.verifyTenantContext(any(), any())).thenReturn(result);

        mockMvc.perform(post("/api/v1/referrals/tenant-isolation/verify-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.verified").value(true))
                .andExpect(jsonPath("$.data.requestedCompanyId").value(101));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/tenant-isolation/simulate-boundary returns 200 OK with boundary decision")
    void shouldSimulateIsolationBoundary() throws Exception {
        ReferralTenantIsolationSimulationRequest req = ReferralTenantIsolationSimulationRequest.builder()
                .scenarioType("CROSS_TENANT_IDOR_READ")
                .actorCompanyId(101L)
                .targetCompanyId(202L)
                .targetResourceId(9001L)
                .build();

        ReferralTenantIsolationSimulationResultDto result = ReferralTenantIsolationSimulationResultDto.builder()
                .scenarioType("CROSS_TENANT_IDOR_READ")
                .blocked(true)
                .allowed(false)
                .httpStatus(404)
                .errorCode("REFERRAL_RESOURCE_NOT_FOUND")
                .ruleId("REF-TENANT-001")
                .actorCompanyId(101L)
                .targetCompanyId(202L)
                .build();

        when(tenantIsolationService.simulateIsolationBoundary(any(), any())).thenReturn(result);

        mockMvc.perform(post("/api/v1/referrals/tenant-isolation/simulate-boundary")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.blocked").value(true))
                .andExpect(jsonPath("$.data.httpStatus").value(404))
                .andExpect(jsonPath("$.data.errorCode").value("REFERRAL_RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/tenant-isolation/simulate-boundary returns 400 when required fields are missing")
    void shouldReturn400WhenSimulationRequestInvalid() throws Exception {
        String emptyJson = "{}";

        mockMvc.perform(post("/api/v1/referrals/tenant-isolation/simulate-boundary")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyJson))
                .andExpect(status().isBadRequest());
    }
}
