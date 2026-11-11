package com.hyrrapp.modules.referral.policy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.policy.controller.BountyPolicyCalculationController;
import com.hyrrapp.modules.referral.policy.dto.*;
import com.hyrrapp.modules.referral.policy.enums.*;
import com.hyrrapp.modules.referral.policy.service.BountyRewardCalculationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 39: Configurable Bounty Tiers & Reward Policies REST Controller Tests")
class BountyPolicyCalculationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private BountyRewardCalculationService calculationService;

    @InjectMocks
    private BountyPolicyCalculationController controller;

    private ObjectMapper objectMapper;
    private final Long companyId = 100L;
    private final Long campaignId = 200L;
    private final Long policyId = 1L;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /bounty-policies: Creates new bounty policy draft")
    void testCreatePolicy() throws Exception {
        CreateBountyPolicyRequest request = CreateBountyPolicyRequest.builder()
                .name("Engineering Referral Policy")
                .bountyType(BountyType.TIERED_MILESTONE)
                .accumulationRule(TierAccumulationRule.INCREMENTAL_MILESTONES)
                .tiers(List.of(
                        BountyTierDto.builder()
                                .tierName("Hire Tier")
                                .rewardMilestone(RewardMilestone.CANDIDATE_HIRED)
                                .rewardAmount(new BigDecimal("2000.00"))
                                .build()
                ))
                .build();

        BountyPolicyDto responseDto = BountyPolicyDto.builder()
                .id(policyId)
                .policyCode("POL-2026-001")
                .companyId(companyId)
                .campaignId(campaignId)
                .name("Engineering Referral Policy")
                .bountyType(BountyType.TIERED_MILESTONE)
                .status(BountyPolicyStatus.DRAFT)
                .currentVersionNumber(1)
                .currency("USD")
                .createdAt(LocalDateTime.now())
                .build();

        when(calculationService.createPolicy(eq(companyId), eq(campaignId), any(CreateBountyPolicyRequest.class), any()))
                .thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/bounty-policies", companyId, campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("POL-2026-001"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("GET /bounty-policies/{policyId}: Returns bounty policy by ID")
    void testGetPolicy() throws Exception {
        BountyPolicyDto policyDto = BountyPolicyDto.builder()
                .id(policyId)
                .policyCode("POL-2026-001")
                .name("Engineering Referral Policy")
                .status(BountyPolicyStatus.ACTIVE)
                .build();

        when(calculationService.getPolicy(eq(companyId), eq(campaignId), eq(policyId), any()))
                .thenReturn(policyDto);

        mockMvc.perform(get("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/bounty-policies/{policyId}", companyId, campaignId, policyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("POL-2026-001"));
    }

    @Test
    @DisplayName("POST /bounty-policies/{policyId}/activate: Activates policy")
    void testActivatePolicy() throws Exception {
        BountyPolicyDto activatedDto = BountyPolicyDto.builder()
                .id(policyId)
                .policyCode("POL-2026-001")
                .status(BountyPolicyStatus.ACTIVE)
                .currentVersionNumber(2)
                .build();

        when(calculationService.activatePolicy(eq(companyId), eq(campaignId), eq(policyId), any()))
                .thenReturn(activatedDto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/bounty-policies/{policyId}/activate",
                        companyId, campaignId, policyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /bounty-policies/preview: Evaluates reward calculation preview")
    void testPreviewCalculation() throws Exception {
        RewardCalculationPreviewRequest previewReq = RewardCalculationPreviewRequest.builder()
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        RewardCalculationResultDto previewDto = RewardCalculationResultDto.builder()
                .calculationReference("PREVIEW-12345")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .calculatedRewardAmount(new BigDecimal("1500.00"))
                .currency("USD")
                .eligibilityOutcome(CalculationOutcome.ELIGIBLE)
                .isReserved(false)
                .build();

        when(calculationService.previewCalculation(eq(companyId), eq(campaignId), any(RewardCalculationPreviewRequest.class), any()))
                .thenReturn(previewDto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/bounty-policies/preview",
                        companyId, campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(previewReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eligibilityOutcome").value("ELIGIBLE"))
                .andExpect(jsonPath("$.data.calculatedRewardAmount").value(1500.00))
                .andExpect(jsonPath("$.data.isReserved").value(false));
    }

    @Test
    @DisplayName("POST /bounty-policies/evaluate: Calculates reward and reserves bounty")
    void testEvaluateReward() throws Exception {
        EvaluateRewardRequest evalReq = EvaluateRewardRequest.builder()
                .referralId(11L)
                .applicationId(22L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .rewardObligationReference("OBL-001")
                .build();

        RewardCalculationResultDto resultDto = RewardCalculationResultDto.builder()
                .calculationReference("CALC-999")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .calculatedRewardAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .eligibilityOutcome(CalculationOutcome.ELIGIBLE)
                .reservationReference("RES-888")
                .isReserved(true)
                .build();

        when(calculationService.evaluateAndRecordReward(eq(companyId), eq(campaignId), any(EvaluateRewardRequest.class), any()))
                .thenReturn(resultDto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/bounty-policies/evaluate",
                        companyId, campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(evalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eligibilityOutcome").value("ELIGIBLE"))
                .andExpect(jsonPath("$.data.reservationReference").value("RES-888"))
                .andExpect(jsonPath("$.data.isReserved").value(true));
    }
}

