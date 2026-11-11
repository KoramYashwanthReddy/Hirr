package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 05: Referral Permission Controller Unit & MockMvc Tests")
class ReferralPermissionControllerTest {

    @Mock
    private ReferralAuthorizationService authorizationService;

    @InjectMocks
    private ReferralPermissionController controller;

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
    @DisplayName("GET /api/v1/referrals/permissions/overview returns 200 OK with matrix overview")
    void shouldReturnMatrixOverview() throws Exception {
        ReferralPermissionMatrixOverviewDto overview = ReferralPermissionMatrixOverviewDto.builder()
                .status("ENFORCED")
                .totalPermissions(23)
                .totalPlatformRoles(4)
                .totalCompanyRoles(5)
                .totalMappedRoles(9)
                .financialDisbursementLocked(true)
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(authorizationService.getMatrixOverview()).thenReturn(overview);

        mockMvc.perform(get("/api/v1/referrals/permissions/overview")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ENFORCED"))
                .andExpect(jsonPath("$.data.totalPermissions").value(23))
                .andExpect(jsonPath("$.data.financialDisbursementLocked").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/permissions/definitions returns 200 OK with permission definitions")
    void shouldReturnPermissionDefinitions() throws Exception {
        ReferralPermissionDefinitionDto def = ReferralPermissionDefinitionDto.builder()
                .permission("REFERRAL_CAMPAIGN_MANAGE")
                .category("CAMPAIGN")
                .scope("COMPANY")
                .companyContextRequired(true)
                .allowedPlatformRoles(List.of("SUPER_ADMIN", "ADMIN"))
                .allowedCompanyRoles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER"))
                .build();

        when(authorizationService.getPermissionDefinitions(any(), any())).thenReturn(List.of(def));

        mockMvc.perform(get("/api/v1/referrals/permissions/definitions")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].permission").value("REFERRAL_CAMPAIGN_MANAGE"))
                .andExpect(jsonPath("$.data[0].scope").value("COMPANY"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/permissions/matrix returns 200 OK with role-permission mappings")
    void shouldReturnRolePermissionMatrix() throws Exception {
        ReferralRolePermissionMappingDto roleDto = ReferralRolePermissionMappingDto.builder()
                .roleName("RECRUITER")
                .roleType("COMPANY_ROLE")
                .displayName("Company Recruiter")
                .requiresCompanyMembership(true)
                .grantedPermissions(List.of("REFERRAL_CAMPAIGN_MANAGE"))
                .build();

        when(authorizationService.getRolePermissionMappings()).thenReturn(List.of(roleDto));

        mockMvc.perform(get("/api/v1/referrals/permissions/matrix")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].roleName").value("RECRUITER"))
                .andExpect(jsonPath("$.data[0].roleType").value("COMPANY_ROLE"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/permissions/effective resolves effective permissions for companyId")
    void shouldReturnEffectivePermissions() throws Exception {
        ReferralEffectivePermissionsDto effectiveDto = ReferralEffectivePermissionsDto.builder()
                .userId(42L)
                .userEmail("recruiter@hyrrapp.com")
                .globalRole("USER")
                .evaluatedCompanyId(101L)
                .companyRole("RECRUITER")
                .companyMembershipActive(true)
                .platformAdmin(false)
                .effectivePermissions(List.of("REFERRAL_CAMPAIGN_MANAGE", "REFERRAL_SUBMISSION_OWN_CREATE"))
                .deniedPermissions(List.of("REFERRAL_FINANCIAL_DISBURSE"))
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(authorizationService.getEffectivePermissions(any(), eq(101L))).thenReturn(effectiveDto);

        mockMvc.perform(get("/api/v1/referrals/permissions/effective")
                        .param("companyId", "101")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.evaluatedCompanyId").value(101))
                .andExpect(jsonPath("$.data.companyRole").value("RECRUITER"))
                .andExpect(jsonPath("$.data.companyMembershipActive").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/permissions/evaluate returns 200 OK with authorization decision")
    void shouldEvaluateAccessDecision() throws Exception {
        ReferralAccessEvaluationRequest req = ReferralAccessEvaluationRequest.builder()
                .permission("REFERRAL_ADMINISTRATION_MANAGE")
                .simulatedRole("COMPANY_OWNER")
                .companyId(101L)
                .simulatedActiveMembership(true)
                .build();

        ReferralAccessEvaluationResultDto resultDto = ReferralAccessEvaluationResultDto.builder()
                .permission("REFERRAL_ADMINISTRATION_MANAGE")
                .evaluatedScope("PLATFORM")
                .allowed(false)
                .decision("DENY")
                .httpStatus(403)
                .errorCode("REFERRAL_TENANT_ACCESS_DENIED")
                .rationale("Company roles cannot escalate to platform authority.")
                .evaluatedRole("COMPANY_OWNER")
                .evaluatedCompanyId(101L)
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(authorizationService.evaluateAccess(any(), any())).thenReturn(resultDto);

        mockMvc.perform(post("/api/v1/referrals/permissions/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.allowed").value(false))
                .andExpect(jsonPath("$.data.errorCode").value("REFERRAL_TENANT_ACCESS_DENIED"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/permissions/evaluate returns 400 Bad Request when permission is blank")
    void shouldReturn400WhenPermissionIsBlank() throws Exception {
        ReferralAccessEvaluationRequest invalidReq = ReferralAccessEvaluationRequest.builder()
                .permission("")
                .build();

        mockMvc.perform(post("/api/v1/referrals/permissions/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.permission").exists());
    }

    @Test
    @DisplayName("Should normalize ReferralAccessDeniedException into 403 Forbidden ErrorResponse via GlobalExceptionHandler")
    void shouldNormalizeReferralAccessDeniedExceptionTo403() throws Exception {
        when(authorizationService.getMatrixOverview()).thenThrow(
                new ReferralAccessDeniedException(
                        "REF-AUTH-001",
                        "REFERRAL_POLICY_VIOLATION",
                        "Financial disbursement is locked until Modules 46, 50, and 81 are active."));

        mockMvc.perform(get("/api/v1/referrals/permissions/overview")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("REFERRAL_POLICY_VIOLATION"))
                .andExpect(jsonPath("$.fieldErrors.ruleId").value("REF-AUTH-001"));
    }
}
