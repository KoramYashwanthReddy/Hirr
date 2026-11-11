package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.service.ReferralRiskAssessmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 19: Referral Risk Scoring & Explainable Fraud Assessment Controller Tests")
class ReferralRiskAssessmentControllerTest {

    @Mock
    private ReferralRiskAssessmentService riskService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        ReferralRiskAssessmentController controller = new ReferralRiskAssessmentController(riskService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/{referralId}/risk-assessments - Should trigger risk assessment")
    void shouldAssessReferralRisk() throws Exception {
        ReferralRiskAssessmentDto dto = ReferralRiskAssessmentDto.builder()
                .id(1L)
                .assessmentReference("RRA-12345678")
                .companyId(10L)
                .referralId(50L)
                .riskScore(20)
                .riskCategory(RiskCategory.LOW)
                .recommendedAction(RiskRecommendedAction.ALLOW)
                .requiresHumanReview(false)
                .assessedAt(LocalDateTime.now())
                .build();

        when(riskService.assessReferralRisk(any(), any(), eq(50L), any()))
                .thenReturn(dto);

        AssessReferralRiskRequest request = AssessReferralRiskRequest.builder()
                .activityType("REFERRAL_SUBMISSION")
                .note("Initial assessment")
                .build();

        mockMvc.perform(post("/api/v1/referrals/50/risk-assessments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.assessmentReference").value("RRA-12345678"))
                .andExpect(jsonPath("$.data.riskScore").value(20))
                .andExpect(jsonPath("$.data.riskCategory").value("LOW"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/{referralId}/risk-assessments/latest - Should retrieve latest assessment")
    void shouldGetLatestAssessment() throws Exception {
        ReferralRiskAssessmentDto dto = ReferralRiskAssessmentDto.builder()
                .id(1L)
                .assessmentReference("RRA-LATEST-1")
                .companyId(10L)
                .referralId(50L)
                .riskScore(45)
                .riskCategory(RiskCategory.MEDIUM)
                .recommendedAction(RiskRecommendedAction.MONITOR)
                .build();

        when(riskService.getLatestAssessment(any(), any(), eq(50L)))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referrals/50/risk-assessments/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.assessmentReference").value("RRA-LATEST-1"))
                .andExpect(jsonPath("$.data.riskCategory").value("MEDIUM"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/{referralId}/risk-assessments - Should return assessment history")
    void shouldGetAssessmentHistory() throws Exception {
        ReferralRiskAssessmentDto dto = ReferralRiskAssessmentDto.builder()
                .id(1L)
                .assessmentReference("RRA-HIST-1")
                .referralId(50L)
                .riskScore(15)
                .build();

        when(riskService.getAssessmentHistory(any(), any(), eq(50L), any()))
                .thenReturn(new PageImpl<>(List.of(dto), org.springframework.data.domain.PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/referrals/50/risk-assessments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].assessmentReference").value("RRA-HIST-1"));
    }

    @Test
    @DisplayName("GET /api/v1/referral-risk-assessments/{assessmentId} - Should get assessment details")
    void shouldGetAssessmentDetails() throws Exception {
        ReferralRiskFindingDto finding = ReferralRiskFindingDto.builder()
                .id(10L)
                .ruleCode("ATTR_CONFLICT_UNRESOLVED")
                .findingSeverity(RiskSeverity.HIGH)
                .scoreContribution(30)
                .title("Unresolved Dispute")
                .explanation("Competing claims open")
                .build();

        ReferralRiskAssessmentDto dto = ReferralRiskAssessmentDto.builder()
                .id(1L)
                .assessmentReference("RRA-DET-1")
                .companyId(10L)
                .referralId(50L)
                .riskScore(30)
                .riskCategory(RiskCategory.MEDIUM)
                .findings(List.of(finding))
                .build();

        when(riskService.getAssessmentDetails(any(), any(), eq(1L)))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referral-risk-assessments/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.assessmentReference").value("RRA-DET-1"))
                .andExpect(jsonPath("$.data.findings[0].ruleCode").value("ATTR_CONFLICT_UNRESOLVED"))
                .andExpect(jsonPath("$.data.findings[0].scoreContribution").value(30));
    }

    @Test
    @DisplayName("GET /api/v1/companies/{companyId}/referral-risk/summary - Should return company risk summary")
    void shouldGetCompanyRiskSummary() throws Exception {
        ReferralRiskSummaryDto summary = ReferralRiskSummaryDto.builder()
                .companyId(10L)
                .totalAssessedReferrals(150L)
                .requiresReviewCount(12L)
                .averageRiskScore(22.5)
                .categoryDistribution(Map.of("LOW", 110L, "MEDIUM", 28L, "HIGH", 10L, "CRITICAL", 2L))
                .scoringPolicyVersion("RISK-POL-V1")
                .build();

        when(riskService.getCompanyRiskSummary(any(), eq(10L)))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/companies/10/referral-risk/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalAssessedReferrals").value(150))
                .andExpect(jsonPath("$.data.requiresReviewCount").value(12))
                .andExpect(jsonPath("$.data.averageRiskScore").value(22.5));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-risk/rules - Should return list of risk rules")
    void shouldListRiskRules() throws Exception {
        ReferralRiskRuleDto rule = ReferralRiskRuleDto.builder()
                .id(1L)
                .ruleCode("ATTR_CONFLICT_UNRESOLVED")
                .ruleName("Unresolved Conflict")
                .category(RiskRuleCategory.ATTRIBUTION_INTEGRITY)
                .weight(30)
                .severity(RiskSeverity.HIGH)
                .enabled(true)
                .build();

        when(riskService.getRiskRules(any(), any(), any()))
                .thenReturn(List.of(rule));

        mockMvc.perform(get("/api/v1/admin/referral-risk/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].ruleCode").value("ATTR_CONFLICT_UNRESOLVED"))
                .andExpect(jsonPath("$.data[0].weight").value(30));
    }

    @Test
    @DisplayName("PUT /api/v1/admin/referral-risk/rules/{ruleId} - Should update risk rule")
    void shouldUpdateRiskRule() throws Exception {
        ReferralRiskRuleDto updated = ReferralRiskRuleDto.builder()
                .id(1L)
                .ruleCode("ATTR_CONFLICT_UNRESOLVED")
                .weight(40)
                .severity(RiskSeverity.CRITICAL)
                .enabled(true)
                .build();

        when(riskService.updateRiskRule(any(), eq(1L), any()))
                .thenReturn(updated);

        UpdateRiskRuleRequest request = UpdateRiskRuleRequest.builder()
                .weight(40)
                .severity(RiskSeverity.CRITICAL)
                .reason("Fraud calibration")
                .build();

        mockMvc.perform(put("/api/v1/admin/referral-risk/rules/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.weight").value(40))
                .andExpect(jsonPath("$.data.severity").value("CRITICAL"));
    }
}

