package com.hyrrapp.modules.referral.distribution;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.distribution.controller.PlatformCommissionDistributionController;
import com.hyrrapp.modules.referral.distribution.dto.*;
import com.hyrrapp.modules.referral.distribution.enums.*;
import com.hyrrapp.modules.referral.distribution.service.PlatformCommissionDistributionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 40: Platform Commission & Distribution REST Controller Tests")
class PlatformCommissionDistributionControllerTest {

    private MockMvc mockMvc;

    @Mock
    private PlatformCommissionDistributionService distributionService;

    @InjectMocks
    private PlatformCommissionDistributionController controller;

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
    @DisplayName("POST /commission-policies: Creates new commission policy")
    void testCreatePolicy() throws Exception {
        CreateCommissionPolicyRequest request = CreateCommissionPolicyRequest.builder()
                .policyName("Tech Division 10% Commission")
                .scope(PolicyScope.COMPANY_OVERRIDE)
                .companyId(companyId)
                .policyType(PolicyType.COMMISSION)
                .feeCalculationType(FeeCalculationType.PERCENTAGE)
                .ratePercentage(new BigDecimal("10.0000"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .build();

        CommissionPolicyDto responseDto = CommissionPolicyDto.builder()
                .id(policyId)
                .policyCode("COM-2026-001")
                .policyName("Tech Division 10% Commission")
                .status(CommissionPolicyStatus.DRAFT)
                .ratePercentage(new BigDecimal("10.0000"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .build();

        when(distributionService.createPolicy(any(CreateCommissionPolicyRequest.class), any()))
                .thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/referral/commission-policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("COM-2026-001"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("GET /commission-policies/{policyId}: Retrieves commission policy by ID")
    void testGetPolicy() throws Exception {
        CommissionPolicyDto responseDto = CommissionPolicyDto.builder()
                .id(policyId)
                .policyCode("COM-2026-001")
                .policyName("Tech Division 10% Commission")
                .status(CommissionPolicyStatus.ACTIVE)
                .build();

        when(distributionService.getPolicy(eq(policyId), any()))
                .thenReturn(responseDto);

        mockMvc.perform(get("/api/v1/referral/commission-policies/{policyId}", policyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("COM-2026-001"));
    }

    @Test
    @DisplayName("POST /commission-policies/{policyId}/activate: Activates commission policy")
    void testActivatePolicy() throws Exception {
        CommissionPolicyDto responseDto = CommissionPolicyDto.builder()
                .id(policyId)
                .policyCode("COM-2026-001")
                .status(CommissionPolicyStatus.ACTIVE)
                .build();

        when(distributionService.activatePolicy(eq(policyId), any()))
                .thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/referral/commission-policies/{policyId}/activate", policyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /reward-distributions/preview: Evaluates distribution preview")
    void testPreviewDistribution() throws Exception {
        DistributionPreviewRequest request = DistributionPreviewRequest.builder()
                .grossBountyAmount(new BigDecimal("1000.00"))
                .build();

        RewardDistributionResultDto resultDto = RewardDistributionResultDto.builder()
                .distributionReference("PREVIEW-DIST-01")
                .grossBountyAmount(new BigDecimal("1000.00"))
                .platformCommissionAmount(new BigDecimal("100.00"))
                .serviceFeeAmount(new BigDecimal("50.00"))
                .netReferrerRewardAmount(new BigDecimal("850.00"))
                .companyTotalCost(new BigDecimal("1000.00"))
                .currency("USD")
                .distributionStatus(DistributionStatus.CALCULATED)
                .build();

        when(distributionService.previewDistribution(eq(companyId), eq(campaignId), any(DistributionPreviewRequest.class), any()))
                .thenReturn(resultDto);

        mockMvc.perform(post("/api/v1/referral/companies/{companyId}/referral-campaigns/{campaignId}/reward-distributions/preview", companyId, campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.netReferrerRewardAmount").value(850.00))
                .andExpect(jsonPath("$.data.companyTotalCost").value(1000.00));
    }

    @Test
    @DisplayName("POST /reward-distributions/calculate: Calculates and records reward distribution")
    void testCalculateDistribution() throws Exception {
        CalculateDistributionRequest request = CalculateDistributionRequest.builder()
                .referralId(11L)
                .applicationId(22L)
                .rewardObligationReference("OBL-2026-001")
                .grossBountyAmount(new BigDecimal("2000.00"))
                .build();

        RewardDistributionResultDto resultDto = RewardDistributionResultDto.builder()
                .distributionReference("DIST-2026-001")
                .grossBountyAmount(new BigDecimal("2000.00"))
                .platformCommissionAmount(new BigDecimal("200.00"))
                .netReferrerRewardAmount(new BigDecimal("1800.00"))
                .companyTotalCost(new BigDecimal("2000.00"))
                .distributionStatus(DistributionStatus.RESERVED)
                .reservationReference("RES-2026-001")
                .build();

        when(distributionService.calculateAndRecordDistribution(eq(companyId), eq(campaignId), any(CalculateDistributionRequest.class), any()))
                .thenReturn(resultDto);

        mockMvc.perform(post("/api/v1/referral/companies/{companyId}/referral-campaigns/{campaignId}/reward-distributions/calculate", companyId, campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.distributionReference").value("DIST-2026-001"))
                .andExpect(jsonPath("$.data.reservationReference").value("RES-2026-001"));
    }
}

