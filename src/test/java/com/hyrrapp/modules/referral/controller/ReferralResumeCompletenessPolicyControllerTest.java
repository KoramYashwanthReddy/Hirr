package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.*;
import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyScope;
import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyStatus;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 29: Referral Resume Completeness Policy Controller Tests")
class ReferralResumeCompletenessPolicyControllerTest {

    @Mock
    private ReferralResumeCompletenessPolicyService policyService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal testAdmin;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testAdmin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testAdmin, null, testAdmin.getAuthorities())
        );

        ReferralResumeCompletenessPolicyController controller = new ReferralResumeCompletenessPolicyController(policyService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral-resume-completeness-policies creates policy")
    void testCreatePolicy() throws Exception {
        CreateCompletenessPolicyRequest req = CreateCompletenessPolicyRequest.builder()
                .policyCode("POLICY_TEST_ACME")
                .name("Acme Custom Completeness Policy")
                .scope(CompletenessPolicyScope.COMPANY)
                .companyId(10L)
                .rules(List.of(CompletenessRuleConfigDto.builder().ruleCode("EMAIL_REQUIRED").enabled(true).build()))
                .build();

        CompletenessPolicyDto responseDto = CompletenessPolicyDto.builder()
                .id(99L)
                .policyCode("POLICY_TEST_ACME")
                .name("Acme Custom Completeness Policy")
                .scope(CompletenessPolicyScope.COMPANY)
                .activeVersion(1)
                .status(CompletenessPolicyStatus.ACTIVE)
                .build();

        when(policyService.createPolicy(any(CreateCompletenessPolicyRequest.class), any()))
                .thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/admin/referral-resume-completeness-policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(99))
                .andExpect(jsonPath("$.data.policyCode").value("POLICY_TEST_ACME"))
                .andExpect(jsonPath("$.data.activeVersion").value(1));
    }

    @Test
    @DisplayName("PUT /api/v1/admin/referral-resume-completeness-policies/{policyId} updates policy")
    void testUpdatePolicy() throws Exception {
        UpdateCompletenessPolicyRequest req = UpdateCompletenessPolicyRequest.builder()
                .name("Updated Acme Completeness Policy")
                .changeSummary("Tightened skill minimums")
                .build();

        CompletenessPolicyDto responseDto = CompletenessPolicyDto.builder()
                .id(99L)
                .policyCode("POLICY_TEST_ACME")
                .name("Updated Acme Completeness Policy")
                .activeVersion(2)
                .build();

        when(policyService.updatePolicy(eq(99L), any(UpdateCompletenessPolicyRequest.class), any()))
                .thenReturn(responseDto);

        mockMvc.perform(put("/api/v1/admin/referral-resume-completeness-policies/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activeVersion").value(2))
                .andExpect(jsonPath("$.data.name").value("Updated Acme Completeness Policy"));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-resume-completeness-policies/effective resolves policy")
    void testResolveEffectivePolicy() throws Exception {
        CompletenessPolicyDto responseDto = CompletenessPolicyDto.builder()
                .id(1L)
                .policyCode("POLICY_PLATFORM_DEFAULT")
                .scope(CompletenessPolicyScope.PLATFORM_DEFAULT)
                .activeVersion(1)
                .build();

        when(policyService.resolveEffectivePolicy(eq(10L), eq(20L), eq(30L)))
                .thenReturn(responseDto);

        mockMvc.perform(get("/api/v1/admin/referral-resume-completeness-policies/effective?companyId=10&jobId=20&campaignId=30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("POLICY_PLATFORM_DEFAULT"));
    }
}

