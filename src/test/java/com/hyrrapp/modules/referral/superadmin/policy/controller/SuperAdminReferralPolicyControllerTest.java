package com.hyrrapp.modules.referral.superadmin.policy.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.superadmin.policy.dto.*;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import com.hyrrapp.modules.referral.superadmin.policy.service.GlobalReferralPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 84: Super Admin Referral Policy Controller Tests")
class SuperAdminReferralPolicyControllerTest {

    @Mock
    private GlobalReferralPolicyService policyService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        SuperAdminReferralPolicyController controller = new SuperAdminReferralPolicyController(policyService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("Verify @PreAuthorize requires SUPER_ADMIN or REFERRAL_POLICY_MANAGE")
    void shouldHaveProperSecurityAnnotation() {
        PreAuthorize preAuth = SuperAdminReferralPolicyController.class.getAnnotation(PreAuthorize.class);
        assertThat(preAuth).isNotNull();
        assertThat(preAuth.value()).contains("hasRole('SUPER_ADMIN')");
        assertThat(preAuth.value()).contains("hasAuthority('REFERRAL_POLICY_MANAGE')");
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/policies/metrics returns 200 with KPI metrics")
    void shouldGetMetrics() throws Exception {
        GlobalPolicyMetricsDto metrics = GlobalPolicyMetricsDto.builder()
                .totalPolicies(10L)
                .activePolicies(5L)
                .draftPolicies(3L)
                .scheduledPolicies(1L)
                .retiredPolicies(1L)
                .categoryDistribution(Map.of("ELIGIBILITY_CRITERIA", 4L, "REWARD_QUANTITY_CREDITS", 6L))
                .build();

        when(policyService.getPolicyMetrics()).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/superadmin/referrals/policies/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalPolicies").value(10))
                .andExpect(jsonPath("$.data.activePolicies").value(5))
                .andExpect(jsonPath("$.data.draftPolicies").value(3))
                .andExpect(jsonPath("$.data.categoryDistribution.ELIGIBILITY_CRITERIA").value(4));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/policies returns 200 with paginated policy summaries")
    void shouldSearchPolicies() throws Exception {
        GlobalPolicySummaryDto summary = GlobalPolicySummaryDto.builder()
                .id(1L)
                .policyKey("GLOBAL_STANDARD_ELIGIBILITY")
                .name("Global Standard Candidate Eligibility")
                .category(GlobalPolicyCategory.ELIGIBILITY_CRITERIA)
                .description("Eligibility rules")
                .activeVersionNumber(1)
                .currentStatus(GlobalPolicyStatus.ACTIVE)
                .totalVersions(2)
                .updatedAt(LocalDateTime.now())
                .build();

        when(policyService.searchPolicies(any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(summary), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/superadmin/referrals/policies")
                        .param("category", "ELIGIBILITY_CRITERIA")
                        .param("status", "ACTIVE")
                        .param("query", "standard")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].policyKey").value("GLOBAL_STANDARD_ELIGIBILITY"))
                .andExpect(jsonPath("$.data.content[0].activeVersionNumber").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/policies/{policyKey} returns 200 with detail")
    void shouldGetPolicyDetail() throws Exception {
        GlobalPolicySummaryDto summary = GlobalPolicySummaryDto.builder()
                .id(1L)
                .policyKey("GLOBAL_REWARD_RULE")
                .name("Global Reward Rule")
                .category(GlobalPolicyCategory.REWARD_QUANTITY_CREDITS)
                .currentStatus(GlobalPolicyStatus.ACTIVE)
                .activeVersionNumber(1)
                .build();

        GlobalPolicyDetailDto detail = GlobalPolicyDetailDto.builder()
                .summary(summary)
                .activeVersion(GlobalPolicyVersionDto.builder()
                        .policyKey("GLOBAL_REWARD_RULE")
                        .versionNumber(1)
                        .status(GlobalPolicyStatus.ACTIVE)
                        .baseRewardCredits(new BigDecimal("250"))
                        .currencyUnit("HC")
                        .build())
                .versionHistory(Collections.emptyList())
                .auditHistory(Collections.emptyList())
                .build();

        when(policyService.getPolicyDetail("GLOBAL_REWARD_RULE")).thenReturn(detail);

        mockMvc.perform(get("/api/v1/superadmin/referrals/policies/GLOBAL_REWARD_RULE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.summary.policyKey").value("GLOBAL_REWARD_RULE"))
                .andExpect(jsonPath("$.data.activeVersion.currencyUnit").value("HC"));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/policies/{policyKey} returns 404 when not found")
    void shouldReturn404WhenNotFound() throws Exception {
        when(policyService.getPolicyDetail("NON_EXISTENT"))
                .thenThrow(new ReferralNotFoundException("Policy not found with key: NON_EXISTENT"));

        mockMvc.perform(get("/api/v1/superadmin/referrals/policies/NON_EXISTENT"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/superadmin/referrals/policies creates new policy draft")
    void shouldCreatePolicy() throws Exception {
        CreateGlobalPolicyRequest req = CreateGlobalPolicyRequest.builder()
                .policyKey("NEW_POLICY")
                .name("New Policy Name")
                .category(GlobalPolicyCategory.ELIGIBILITY_CRITERIA)
                .coolingOffPeriodDays(30)
                .attributionWindowDays(90)
                .probationPeriodDays(90)
                .baseRewardCredits(new BigDecimal("500"))
                .hiringMilestoneCredits(new BigDecimal("1000"))
                .maxCreditCap(new BigDecimal("3000"))
                .retentionDays(30)
                .expirationDays(365)
                .build();

        GlobalPolicySummaryDto summary = GlobalPolicySummaryDto.builder()
                .id(2L)
                .policyKey("NEW_POLICY")
                .name("New Policy Name")
                .currentStatus(GlobalPolicyStatus.DRAFT)
                .build();

        GlobalPolicyDetailDto created = GlobalPolicyDetailDto.builder()
                .summary(summary)
                .draftVersion(GlobalPolicyVersionDto.builder()
                        .versionNumber(1)
                        .status(GlobalPolicyStatus.DRAFT)
                        .build())
                .build();

        when(policyService.createPolicy(any(), any())).thenReturn(created);

        mockMvc.perform(post("/api/v1/superadmin/referrals/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.summary.policyKey").value("NEW_POLICY"))
                .andExpect(jsonPath("$.data.summary.currentStatus").value("DRAFT"));
    }

    @Test
    @DisplayName("PUT /api/v1/superadmin/referrals/policies/{policyKey}/draft updates policy draft")
    void shouldUpdatePolicyDraft() throws Exception {
        UpdatePolicyDraftRequest req = UpdatePolicyDraftRequest.builder()
                .changeRationale("Updated credits")
                .baseRewardCredits(new BigDecimal("600"))
                .build();

        GlobalPolicyVersionDto updated = GlobalPolicyVersionDto.builder()
                .policyKey("GLOBAL_TEST")
                .versionNumber(2)
                .status(GlobalPolicyStatus.DRAFT)
                .baseRewardCredits(new BigDecimal("600"))
                .currencyUnit("HC")
                .build();

        when(policyService.updatePolicyDraft(eq("GLOBAL_TEST"), any(), any())).thenReturn(updated);

        mockMvc.perform(put("/api/v1/superadmin/referrals/policies/GLOBAL_TEST/draft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.versionNumber").value(2))
                .andExpect(jsonPath("$.data.baseRewardCredits").value(600));
    }

    @Test
    @DisplayName("POST /api/v1/superadmin/referrals/policies/{policyKey}/validate validates draft rules")
    void shouldValidateDraft() throws Exception {
        PolicyValidationResultDto valResult = PolicyValidationResultDto.builder()
                .valid(true)
                .errors(Collections.emptyList())
                .warnings(List.of("Retention period exceeds 30 days"))
                .validatedAt(LocalDateTime.now())
                .build();

        when(policyService.validatePolicyDraft("GLOBAL_TEST")).thenReturn(valResult);

        mockMvc.perform(post("/api/v1/superadmin/referrals/policies/GLOBAL_TEST/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.warnings[0]").value("Retention period exceeds 30 days"));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/policies/{policyKey}/diff returns diff entries")
    void shouldGetDiff() throws Exception {
        PolicyDiffResultDto diff = PolicyDiffResultDto.builder()
                .policyKey("GLOBAL_TEST")
                .draftVersionNumber(2)
                .activeVersionNumber(1)
                .summary("Found differences")
                .fieldDifferences(List.of(
                        PolicyDiffResultDto.FieldDiffDto.builder()
                                .fieldName("Base Reward Credits")
                                .oldValue("500 HC")
                                .newValue("600 HC")
                                .impactExplanation("Base credits modified")
                                .build()
                ))
                .build();

        when(policyService.compareDraftWithActive("GLOBAL_TEST")).thenReturn(diff);

        mockMvc.perform(get("/api/v1/superadmin/referrals/policies/GLOBAL_TEST/diff"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.fieldDifferences[0].fieldName").value("Base Reward Credits"));
    }

    @Test
    @DisplayName("POST /api/v1/superadmin/referrals/policies/{policyKey}/publish publishes policy version")
    void shouldPublishPolicy() throws Exception {
        PublishPolicyRequest req = PublishPolicyRequest.builder()
                .changeRationale("Production release")
                .build();

        GlobalPolicyVersionDto published = GlobalPolicyVersionDto.builder()
                .policyKey("GLOBAL_TEST")
                .versionNumber(2)
                .status(GlobalPolicyStatus.ACTIVE)
                .versionChecksum("sha256-hash-value")
                .publishedAt(LocalDateTime.now())
                .currencyUnit("HC")
                .build();

        when(policyService.publishPolicy(eq("GLOBAL_TEST"), any(), any())).thenReturn(published);

        mockMvc.perform(post("/api/v1/superadmin/referrals/policies/GLOBAL_TEST/publish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.versionChecksum").value("sha256-hash-value"));
    }

    @Test
    @DisplayName("POST /api/v1/superadmin/referrals/policies/{policyKey}/retire retires active policy")
    void shouldRetirePolicy() throws Exception {
        GlobalPolicyVersionDto retired = GlobalPolicyVersionDto.builder()
                .policyKey("GLOBAL_TEST")
                .versionNumber(2)
                .status(GlobalPolicyStatus.RETIRED)
                .retiredAt(LocalDateTime.now())
                .currencyUnit("HC")
                .build();

        when(policyService.retirePolicy(eq("GLOBAL_TEST"), any(), any())).thenReturn(retired);

        mockMvc.perform(post("/api/v1/superadmin/referrals/policies/GLOBAL_TEST/retire")
                        .param("reason", "Decommissioned"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("RETIRED"));
    }
}
