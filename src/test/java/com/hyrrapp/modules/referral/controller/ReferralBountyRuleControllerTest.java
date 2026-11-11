package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.BountyRewardType;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.EligibilityEvaluationOutcome;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.service.ReferralBountyRuleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 12: Referral Bounty Rule Controller Tests")
class ReferralBountyRuleControllerTest {

    @Mock
    private ReferralBountyRuleService bountyRuleService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        ReferralBountyRuleController controller = new ReferralBountyRuleController(bountyRuleService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{id}/bounty-rules returns 200 with rules list")
    void shouldGetRulesForCampaign() throws Exception {
        ReferralBountyRuleDto rule = ReferralBountyRuleDto.builder()
                .id(1L)
                .campaignId(100L)
                .companyId(101L)
                .ruleName("Standard Hire Bounty")
                .status(BountyRuleStatus.ACTIVE)
                .rewardType(BountyRewardType.FIXED_AMOUNT)
                .bountyAmount(new BigDecimal("2500.00"))
                .currency("USD")
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .ruleVersion(1)
                .build();

        when(bountyRuleService.getRulesForCampaign(any(), eq(101L), eq(100L), isNull()))
                .thenReturn(List.of(rule));

        mockMvc.perform(get("/api/v1/referrals/campaigns/100/bounty-rules")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].ruleName").value("Standard Hire Bounty"))
                .andExpect(jsonPath("$.data[0].bountyAmount").value(2500.00));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{id}/bounty-rules creates rule and returns 201 Created")
    void shouldCreateBountyRule() throws Exception {
        CreateBountyRuleRequest request = CreateBountyRuleRequest.builder()
                .ruleName("Engineering Hire Bounty")
                .bountyAmount(new BigDecimal("3000.00"))
                .currency("USD")
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .rewardType(BountyRewardType.FIXED_AMOUNT)
                .build();

        ReferralBountyRuleDto created = ReferralBountyRuleDto.builder()
                .id(2L)
                .campaignId(100L)
                .companyId(101L)
                .ruleName("Engineering Hire Bounty")
                .status(BountyRuleStatus.DRAFT)
                .bountyAmount(new BigDecimal("3000.00"))
                .currency("USD")
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .ruleVersion(1)
                .build();

        when(bountyRuleService.createRule(any(), eq(101L), eq(100L), any(CreateBountyRuleRequest.class)))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/referrals/campaigns/100/bounty-rules")
                        .param("companyId", "101")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{id}/bounty-rules with invalid body returns 400 Bad Request")
    void shouldRejectInvalidCreateRuleRequest() throws Exception {
        CreateBountyRuleRequest invalidRequest = CreateBountyRuleRequest.builder()
                .ruleName("") // blank
                .bountyAmount(new BigDecimal("-50.00")) // negative
                .currency("INVALID") // not 3 letters
                .build();

        mockMvc.perform(post("/api/v1/referrals/campaigns/100/bounty-rules")
                        .param("companyId", "101")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/referrals/bounty-rules/{id} returns 200 with rule details")
    void shouldGetRuleById() throws Exception {
        ReferralBountyRuleDto rule = ReferralBountyRuleDto.builder()
                .id(1L)
                .companyId(101L)
                .campaignId(100L)
                .ruleName("Senior Hire Rule")
                .status(BountyRuleStatus.ACTIVE)
                .build();

        when(bountyRuleService.getRuleById(any(), eq(101L), eq(1L))).thenReturn(rule);

        mockMvc.perform(get("/api/v1/referrals/bounty-rules/1")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.ruleName").value("Senior Hire Rule"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/bounty-rules/{id} not found returns 404")
    void shouldReturn404WhenRuleNotFound() throws Exception {
        when(bountyRuleService.getRuleById(any(), eq(101L), eq(999L)))
                .thenThrow(new ReferralNotFoundException("Referral bounty rule not found with ID: 999"));

        mockMvc.perform(get("/api/v1/referrals/bounty-rules/999")
                        .param("companyId", "101"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/bounty-rules/{id}/activate returns 200 with activated rule")
    void shouldActivateRule() throws Exception {
        ReferralBountyRuleDto activated = ReferralBountyRuleDto.builder()
                .id(1L)
                .status(BountyRuleStatus.ACTIVE)
                .build();

        when(bountyRuleService.activateRule(any(), eq(101L), eq(1L))).thenReturn(activated);

        mockMvc.perform(post("/api/v1/referrals/bounty-rules/1/activate")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/bounty-rules/{id}/versions returns 200 with version history")
    void shouldGetRuleVersions() throws Exception {
        ReferralBountyRuleVersionDto version = ReferralBountyRuleVersionDto.builder()
                .id(10L)
                .ruleId(1L)
                .ruleVersion(1)
                .ruleName("Initial Active Rule")
                .bountyAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .snapshotReason("Rule modified while ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();

        when(bountyRuleService.getRuleVersions(any(), eq(101L), eq(1L))).thenReturn(List.of(version));

        mockMvc.perform(get("/api/v1/referrals/bounty-rules/1/versions")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].ruleVersion").value(1))
                .andExpect(jsonPath("$.data[0].snapshotReason").value("Rule modified while ACTIVE"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/bounty-evaluations/evaluate returns 200 with evaluation outcome")
    void shouldEvaluateRewardEligibility() throws Exception {
        ReferralRewardEvaluationRequest request = ReferralRewardEvaluationRequest.builder()
                .referralId(5001L)
                .campaignId(100L)
                .jobId(501L)
                .milestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        ReferralRewardEvaluationResultDto result = ReferralRewardEvaluationResultDto.builder()
                .evaluationId(77L)
                .referralId(5001L)
                .campaignId(100L)
                .outcome(EligibilityEvaluationOutcome.ELIGIBLE)
                .evaluatedAmount(new BigDecimal("3500.00"))
                .currency("USD")
                .reasonCode("RULE_EVALUATED_ELIGIBLE")
                .reasonMessage("Qualified under rule 'Senior Hire Bounty' (v1)")
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(bountyRuleService.evaluateReferralReward(any(), eq(101L), any(ReferralRewardEvaluationRequest.class)))
                .thenReturn(result);

        mockMvc.perform(post("/api/v1/referrals/bounty-evaluations/evaluate")
                        .param("companyId", "101")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.evaluationId").value(77))
                .andExpect(jsonPath("$.data.outcome").value("ELIGIBLE"))
                .andExpect(jsonPath("$.data.evaluatedAmount").value(3500.00));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/bounty-evaluations/history returns 200 with evaluation history")
    void shouldGetEvaluationHistory() throws Exception {
        ReferralRewardEvaluationResultDto result = ReferralRewardEvaluationResultDto.builder()
                .evaluationId(77L)
                .referralId(5001L)
                .outcome(EligibilityEvaluationOutcome.ELIGIBLE)
                .build();

        when(bountyRuleService.getEvaluationHistory(any(), eq(101L), eq(5001L)))
                .thenReturn(List.of(result));

        mockMvc.perform(get("/api/v1/referrals/bounty-evaluations/history")
                        .param("referralId", "5001")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].referralId").value(5001));
    }

    @Test
    @DisplayName("Unauthorized tenant access returns 403 Forbidden")
    void shouldReturn403WhenTenantAccessDenied() throws Exception {
        when(bountyRuleService.getRulesForCampaign(any(), eq(999L), eq(100L), isNull()))
                .thenThrow(new ReferralAccessDeniedException("Cross-tenant access forbidden"));

        mockMvc.perform(get("/api/v1/referrals/campaigns/100/bounty-rules")
                        .param("companyId", "999"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }
}

