package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralType;
import com.hyrrapp.modules.referral.service.ReferralCampaignLifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 10: Referral Campaign Controller Tests")
class ReferralCampaignControllerTest {

    @Mock
    private ReferralCampaignLifecycleService campaignLifecycleService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        ReferralCampaignController controller = new ReferralCampaignController(campaignLifecycleService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns creates campaign and returns 201")
    void shouldCreateCampaign() throws Exception {
        ReferralCampaignCreateRequest request = ReferralCampaignCreateRequest.builder()
                .name("Senior Java Engineers")
                .bountyAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .startDate(LocalDateTime.now().plusDays(1))
                .referralType(ReferralType.EMPLOYEE_INTERNAL)
                .build();

        ReferralCampaignDto created = ReferralCampaignDto.builder()
                .id(101L)
                .companyId(1L)
                .campaignCode("CAMP-JAVA-2026")
                .name("Senior Java Engineers")
                .status(ReferralCampaignStatus.DRAFT)
                .bountyAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .allowedNextStatuses(Set.of(ReferralCampaignStatus.SCHEDULED, ReferralCampaignStatus.ACTIVE, ReferralCampaignStatus.CANCELLED))
                .build();

        when(campaignLifecycleService.createCampaign(any(), eq(1L), any(ReferralCampaignCreateRequest.class)))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/referrals/campaigns")
                        .param("companyId", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(101))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.name").value("Senior Java Engineers"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns returns 200 with Page of campaigns")
    void shouldListCampaigns() throws Exception {
        ReferralCampaignDto campaign = ReferralCampaignDto.builder()
                .id(101L)
                .companyId(1L)
                .campaignCode("CAMP-JAVA")
                .name("Java Engineers")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        when(campaignLifecycleService.listCampaigns(any(), eq(1L), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(campaign), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/referrals/campaigns")
                        .param("companyId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(101))
                .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{id}/activate activates campaign and returns 200")
    void shouldActivateCampaign() throws Exception {
        ReferralCampaignDto activated = ReferralCampaignDto.builder()
                .id(101L)
                .status(ReferralCampaignStatus.ACTIVE)
                .activatedAt(LocalDateTime.now())
                .build();

        when(campaignLifecycleService.activateCampaign(any(), isNull(), eq(101L))).thenReturn(activated);

        mockMvc.perform(post("/api/v1/referrals/campaigns/101/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{id}/pause pauses campaign and returns 200")
    void shouldPauseCampaign() throws Exception {
        ReferralCampaignDto paused = ReferralCampaignDto.builder()
                .id(101L)
                .status(ReferralCampaignStatus.PAUSED)
                .build();

        when(campaignLifecycleService.pauseCampaign(any(), isNull(), eq(101L), eq("Budget review")))
                .thenReturn(paused);

        mockMvc.perform(post("/api/v1/referrals/campaigns/101/pause")
                        .param("reason", "Budget review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PAUSED"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{id}/cancel cancels campaign with reason and returns 200")
    void shouldCancelCampaign() throws Exception {
        ReferralCampaignDto cancelled = ReferralCampaignDto.builder()
                .id(101L)
                .status(ReferralCampaignStatus.CANCELLED)
                .cancellationReason("Project deprioritized")
                .build();

        when(campaignLifecycleService.cancelCampaign(any(), isNull(), eq(101L), eq("Project deprioritized")))
                .thenReturn(cancelled);

        mockMvc.perform(post("/api/v1/referrals/campaigns/101/cancel")
                        .param("reason", "Project deprioritized"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancellationReason").value("Project deprioritized"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{id}/history returns 200 with lifecycle history")
    void shouldGetLifecycleHistory() throws Exception {
        ReferralCampaignLifecycleHistoryDto historyDto = ReferralCampaignLifecycleHistoryDto.builder()
                .id(1L)
                .campaignId(101L)
                .companyId(1L)
                .fromStatus(ReferralCampaignStatus.DRAFT)
                .toStatus(ReferralCampaignStatus.ACTIVE)
                .actorRole("COMPANY_ADMIN")
                .transitionTimestamp(LocalDateTime.now())
                .build();

        when(campaignLifecycleService.getCampaignLifecycleHistory(any(), isNull(), eq(101L), any()))
                .thenReturn(new PageImpl<>(List.of(historyDto), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/referrals/campaigns/101/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].toStatus").value("ACTIVE"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{id} returns 404 when campaign not found")
    void shouldReturn404WhenNotFound() throws Exception {
        when(campaignLifecycleService.getCampaignById(any(), isNull(), eq(999L)))
                .thenThrow(new ReferralNotFoundException("REFERRAL_RESOURCE_NOT_FOUND", "Campaign not found"));

        mockMvc.perform(get("/api/v1/referrals/campaigns/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REFERRAL_RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/workspace-summary returns 200 with summary dto")
    void shouldGetWorkspaceSummary() throws Exception {
        RecruiterReferralWorkspaceSummaryDto summary = RecruiterReferralWorkspaceSummaryDto.builder()
                .companyId(1L)
                .companyRole("RECRUITER")
                .canManageCampaigns(true)
                .canViewRewardMetrics(true)
                .totalCampaigns(5)
                .activeCampaigns(3)
                .draftCampaigns(1)
                .scheduledCampaigns(1)
                .totalReferralsAttributed(12)
                .referralsProgressing(7)
                .completedReferrals(2)
                .confirmedQualifyingRewardsCount(2L)
                .totalConfirmedCreditRewards(new BigDecimal("1000.00"))
                .rewardUnitType(com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS)
                .build();

        when(campaignLifecycleService.getWorkspaceSummary(any(), eq(1L))).thenReturn(summary);

        mockMvc.perform(get("/api/v1/referrals/campaigns/workspace-summary")
                        .param("companyId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(1))
                .andExpect(jsonPath("$.data.totalCampaigns").value(5))
                .andExpect(jsonPath("$.data.activeCampaigns").value(3))
                .andExpect(jsonPath("$.data.totalConfirmedCreditRewards").value(1000.00));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{id}/participation returns 200 with participation summary")
    void shouldGetCampaignParticipationSummary() throws Exception {
        ReferralCampaignParticipationSummaryDto participation = ReferralCampaignParticipationSummaryDto.builder()
                .campaignId(101L)
                .companyId(1L)
                .campaignCode("CAMP-JAVA")
                .campaignName("Java Engineers")
                .status(ReferralCampaignStatus.ACTIVE)
                .associatedJobsCount(2)
                .activeJobsCount(1)
                .activeReferralTokensCount(3)
                .totalReferralsAttributed(8)
                .completedReferrals(1)
                .rewardMetricsAuthorized(true)
                .configuredDefaultCreditReward(new BigDecimal("500.00"))
                .totalIssuedCredits(new BigDecimal("500.00"))
                .build();

        when(campaignLifecycleService.getCampaignParticipationSummary(any(), eq(1L), eq(101L)))
                .thenReturn(participation);

        mockMvc.perform(get("/api/v1/referrals/campaigns/101/participation")
                        .param("companyId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.campaignId").value(101))
                .andExpect(jsonPath("$.data.totalReferralsAttributed").value(8))
                .andExpect(jsonPath("$.data.configuredDefaultCreditReward").value(500.00));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns with jobId queries job-filtered campaigns")
    void shouldListCampaignsFilteredByJobId() throws Exception {
        ReferralCampaignDto campaign = ReferralCampaignDto.builder()
                .id(101L)
                .companyId(1L)
                .campaignCode("CAMP-JAVA")
                .name("Java Engineers")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        when(campaignLifecycleService.listCampaigns(any(), eq(1L), isNull(), isNull(), eq(55L), any()))
                .thenReturn(new PageImpl<>(List.of(campaign), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/referrals/campaigns")
                        .param("companyId", "1")
                        .param("jobId", "55"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(101));
    }
}

