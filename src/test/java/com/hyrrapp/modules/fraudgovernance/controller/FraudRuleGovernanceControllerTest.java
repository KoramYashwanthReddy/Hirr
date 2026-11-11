package com.hyrrapp.modules.fraudgovernance.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.fraudgovernance.dto.*;
import com.hyrrapp.modules.fraudgovernance.model.RuleCategory;
import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import com.hyrrapp.modules.fraudgovernance.model.ValidationStatus;
import com.hyrrapp.modules.fraudgovernance.model.ValidationType;
import com.hyrrapp.modules.fraudgovernance.service.FraudRuleGovernanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 27: Fraud Rule Governance Controller Tests")
class FraudRuleGovernanceControllerTest {

    private MockMvc mockMvc;

    @Mock
    private FraudRuleGovernanceService governanceService;

    @InjectMocks
    private FraudRuleGovernanceController controller;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /rules creates rule and returns 200 OK")
    void testCreateRule() throws Exception {
        FraudRuleDefinitionDto dto = FraudRuleDefinitionDto.builder()
                .id(1L)
                .ruleCode("RULE_TEST")
                .ruleName("Test Rule")
                .category(RuleCategory.COMBINED_RISK_SCORING)
                .status(RuleStatus.ACTIVE)
                .currentActiveVersionNumber(1)
                .build();

        when(governanceService.createRule(any(), any(CreateRuleRequest.class))).thenReturn(dto);

        CreateRuleRequest req = CreateRuleRequest.builder()
                .ruleCode("RULE_TEST")
                .ruleName("Test Rule")
                .category(RuleCategory.COMBINED_RISK_SCORING)
                .sourceModule("MODULE_27")
                .initialConfigJson("{\"threshold\": 50}")
                .initialChangeRationale("Initial seed")
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-governance/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ruleCode").value("RULE_TEST"))
                .andExpect(jsonPath("$.data.currentActiveVersionNumber").value(1));
    }

    @Test
    @DisplayName("GET /rules lists rules matching filters")
    void testListRules() throws Exception {
        FraudRuleDefinitionDto dto = FraudRuleDefinitionDto.builder()
                .id(1L)
                .ruleCode("RULE_TEST")
                .category(RuleCategory.VELOCITY_LIMITING)
                .status(RuleStatus.ACTIVE)
                .build();

        when(governanceService.getRules(any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/admin/referral-fraud-governance/rules")
                        .param("category", "VELOCITY_LIMITING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].ruleCode").value("RULE_TEST"));
    }

    @Test
    @DisplayName("GET /rules/{ruleCode} returns rule details")
    void testGetRuleByCode() throws Exception {
        FraudRuleDefinitionDto dto = FraudRuleDefinitionDto.builder()
                .id(1L)
                .ruleCode("VELOCITY_MAX_PER_HOUR")
                .status(RuleStatus.ACTIVE)
                .build();

        when(governanceService.getRule(any(), eq("VELOCITY_MAX_PER_HOUR"))).thenReturn(dto);

        mockMvc.perform(get("/api/v1/admin/referral-fraud-governance/rules/VELOCITY_MAX_PER_HOUR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ruleCode").value("VELOCITY_MAX_PER_HOUR"));
    }

    @Test
    @DisplayName("POST /rules/{ruleCode}/versions creates draft version")
    void testCreateDraftVersion() throws Exception {
        FraudRuleVersionDto dto = FraudRuleVersionDto.builder()
                .id(10L)
                .versionNumber(2)
                .status(RuleStatus.DRAFT)
                .build();

        when(governanceService.createDraftVersion(any(), eq("RULE_TEST"), any())).thenReturn(dto);

        CreateRuleVersionRequest req = CreateRuleVersionRequest.builder()
                .configJson("{\"threshold\": 50}")
                .changeSummary("Tuning threshold")
                .changeRationale("Operational tuning")
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-governance/rules/RULE_TEST/versions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.versionNumber").value(2))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("GET /rules/{ruleCode}/compare returns diff")
    void testCompareVersions() throws Exception {
        VersionDiffDto diff = VersionDiffDto.builder()
                .ruleCode("RULE_DIFF")
                .baseVersionNumber(1)
                .targetVersionNumber(2)
                .diffSummary("1 modification found")
                .build();

        when(governanceService.compareVersions(any(), eq("RULE_DIFF"), eq(1), eq(2)))
                .thenReturn(diff);

        mockMvc.perform(get("/api/v1/admin/referral-fraud-governance/rules/RULE_DIFF/compare")
                        .param("baseVersion", "1")
                        .param("targetVersion", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.diffSummary").value("1 modification found"));
    }

    @Test
    @DisplayName("POST /rules/{ruleCode}/versions/{versionNumber}/validate runs validation")
    void testValidateVersion() throws Exception {
        RuleValidationResultDto res = RuleValidationResultDto.builder()
                .runReference("VAL-12345")
                .validationType(ValidationType.DRY_RUN)
                .status(ValidationStatus.PASSED)
                .build();

        when(governanceService.validateVersion(any(), eq("RULE_TEST"), eq(1), any())).thenReturn(res);

        ValidateRuleVersionRequest req = ValidateRuleVersionRequest.builder()
                .validationType(ValidationType.DRY_RUN)
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-governance/rules/RULE_TEST/versions/1/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PASSED"));
    }

    @Test
    @DisplayName("POST /rules/{ruleCode}/versions/{versionNumber}/approve records approval")
    void testApproveVersion() throws Exception {
        FraudRuleVersionDto dto = FraudRuleVersionDto.builder()
                .id(10L)
                .status(RuleStatus.APPROVED)
                .build();

        when(governanceService.approveVersion(any(), eq("RULE_TEST"), eq(2), any())).thenReturn(dto);

        ApproveVersionRequest req = ApproveVersionRequest.builder()
                .decision("APPROVED")
                .decisionNotes("Reviewed and verified")
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-governance/rules/RULE_TEST/versions/2/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("APPROVED"));
    }

    @Test
    @DisplayName("POST /rules/{ruleCode}/versions/{versionNumber}/activate activates version")
    void testActivateVersion() throws Exception {
        FraudRuleDefinitionDto dto = FraudRuleDefinitionDto.builder()
                .id(1L)
                .currentActiveVersionNumber(2)
                .status(RuleStatus.ACTIVE)
                .build();

        when(governanceService.activateVersion(any(), eq("RULE_TEST"), eq(2), any())).thenReturn(dto);

        ActivateVersionRequest req = ActivateVersionRequest.builder()
                .reason("Production rollout")
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-governance/rules/RULE_TEST/versions/2/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currentActiveVersionNumber").value(2));
    }

    @Test
    @DisplayName("POST /rules/{ruleCode}/rollback rolls back rule")
    void testRollbackRule() throws Exception {
        FraudRuleDefinitionDto dto = FraudRuleDefinitionDto.builder()
                .id(1L)
                .currentActiveVersionNumber(1)
                .status(RuleStatus.ACTIVE)
                .build();

        when(governanceService.rollbackRule(any(), eq("RULE_TEST"), any())).thenReturn(dto);

        RollbackRuleRequest req = RollbackRuleRequest.builder()
                .targetVersionNumber(1)
                .rollbackReason("Reverting anomaly")
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-governance/rules/RULE_TEST/rollback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currentActiveVersionNumber").value(1));
    }

    @Test
    @DisplayName("POST /rules/{ruleCode}/calibrate runs threshold calibration simulation")
    void testCalibrate() throws Exception {
        ThresholdCalibrationResultDto res = ThresholdCalibrationResultDto.builder()
                .ruleCode("VELOCITY_MAX_PER_HOUR")
                .baselineThresholdValue(10.0)
                .candidateThresholdValue(15.0)
                .sampleSizeEvaluated(150)
                .baselineFpRate(0.12)
                .candidateFpRate(0.04)
                .build();

        when(governanceService.calibrateThreshold(any(), eq("VELOCITY_MAX_PER_HOUR"), any())).thenReturn(res);

        CalibrateThresholdRequest req = CalibrateThresholdRequest.builder()
                .candidateThresholdName("MAX_HOURLY_ATTEMPTS")
                .candidateThresholdValue(15.0)
                .evaluationPeriodDays(30)
                .build();

        mockMvc.perform(post("/api/v1/admin/referral-fraud-governance/rules/VELOCITY_MAX_PER_HOUR/calibrate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.candidateFpRate").value(0.04));
    }

    @Test
    @DisplayName("GET /effectiveness returns effectiveness metrics")
    void testGetEffectiveness() throws Exception {
        DetectionEffectivenessDto metrics = DetectionEffectivenessDto.builder()
                .totalInvestigationCases(100)
                .falsePositivesCount(10)
                .falsePositiveRate(0.10)
                .confirmedViolationRate(0.85)
                .build();

        when(governanceService.getEffectivenessAnalytics(any(), any(), anyInt())).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/admin/referral-fraud-governance/effectiveness")
                        .param("lookbackDays", "30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.falsePositiveRate").value(0.10));
    }

    @Test
    @DisplayName("GET /metrics returns high level KPI summary")
    void testGetMetrics() throws Exception {
        GovernanceMetricsDto dto = GovernanceMetricsDto.builder()
                .totalRules(7)
                .activeRules(7)
                .pendingApprovalsCount(1)
                .totalActivations(12)
                .build();

        when(governanceService.getGovernanceMetrics(any())).thenReturn(dto);

        mockMvc.perform(get("/api/v1/admin/referral-fraud-governance/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalRules").value(7));
    }
}
