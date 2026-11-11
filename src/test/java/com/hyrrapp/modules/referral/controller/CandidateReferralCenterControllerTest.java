package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.CandidateReferralDashboardService;
import com.hyrrapp.modules.referral.service.CandidateReferralProgressService;
import com.hyrrapp.modules.referral.service.CandidateReferralSharingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Modules 73, 74 & 75: Candidate Referral Center Controller Tests")
class CandidateReferralCenterControllerTest {

    @Mock
    private CandidateReferralDashboardService dashboardService;

    @Mock
    private CandidateReferralSharingService sharingService;

    @Mock
    private CandidateReferralProgressService progressService;

    @InjectMocks
    private CandidateReferralCenterController controller;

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
    @DisplayName("GET /api/v1/referrals/candidate-center/dashboard - Returns 200 OK and valid JSON")
    void testGetDashboard_Success() throws Exception {
        CandidateReferralMetricsDto metrics = CandidateReferralMetricsDto.builder()
                .totalReferralsSubmitted(12)
                .referralsInProgress(4)
                .referralsQualified(5)
                .referralsHired(3)
                .rewardsEligible(3)
                .rewardsPendingMaturation(1)
                .hirrCreditsEarned(new BigDecimal("1500.00"))
                .hirrCreditsAvailable(new BigDecimal("950.00"))
                .hirrCreditsPending(new BigDecimal("250.00"))
                .hirrCreditsReserved(new BigDecimal("100.00"))
                .build();

        CandidateReferralDashboardDto dto = CandidateReferralDashboardDto.builder()
                .candidateUserId(42L)
                .candidateDisplayName("Yashwanth R.")
                .candidateEmail("yashwanth@example.com")
                .greeting("Good afternoon")
                .metrics(metrics)
                .walletReference("HCA-USR-42")
                .availableCredits(new BigDecimal("950.00"))
                .pendingCredits(new BigDecimal("250.00"))
                .reservedCredits(new BigDecimal("100.00"))
                .lifetimeEarnedCredits(new BigDecimal("1500.00"))
                .recoveryRestrictionActive(false)
                .recentActivity(Collections.emptyList())
                .eligibleCampaignOpportunities(Collections.emptyList())
                .build();

        when(dashboardService.getCandidateReferralDashboard(any(), any(), nullable(Authentication.class)))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referrals/candidate-center/dashboard")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.candidateUserId").value(42))
                .andExpect(jsonPath("$.data.candidateDisplayName").value("Yashwanth R."))
                .andExpect(jsonPath("$.data.candidateEmail").value("yashwanth@example.com"))
                .andExpect(jsonPath("$.data.walletReference").value("HCA-USR-42"))
                .andExpect(jsonPath("$.data.availableCredits").value(950.00))
                .andExpect(jsonPath("$.data.metrics.totalReferralsSubmitted").value(12))
                .andExpect(jsonPath("$.data.metrics.referralsHired").value(3));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/candidate-center/campaigns/discover - Returns 200 OK and paged campaigns")
    void testDiscoverCampaigns_Success() throws Exception {
        CandidateCampaignDiscoveryDto campaign = CandidateCampaignDiscoveryDto.builder()
                .campaignId(501L)
                .campaignCode("CAMP-ENG-01")
                .campaignName("Backend Engineers Campaign")
                .companyId(100L)
                .companyName("Acme Corp")
                .rewardHeadline("Earn 750 HCRED")
                .rewardCredits(new BigDecimal("750.00"))
                .rewardCurrency("HCRED")
                .hasActiveLink(true)
                .existingToken("ref_tok_abc")
                .shareableUrl("/referral/claim?token=ref_tok_abc")
                .status("ACTIVE")
                .build();

        when(sharingService.discoverCampaigns(nullable(Authentication.class), any(), any(), any()))
                .thenReturn(new PageImpl<>(Collections.singletonList(campaign), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/referrals/candidate-center/campaigns/discover")
                        .param("search", "Backend")
                        .param("page", "0")
                        .param("size", "10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].campaignId").value(501))
                .andExpect(jsonPath("$.data.content[0].campaignName").value("Backend Engineers Campaign"))
                .andExpect(jsonPath("$.data.content[0].hasActiveLink").value(true))
                .andExpect(jsonPath("$.data.content[0].existingToken").value("ref_tok_abc"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/candidate-center/links - Creates or retrieves referral link")
    void testCreateOrGetReferralLink_Success() throws Exception {
        CreateOrGetReferralLinkRequest request = CreateOrGetReferralLinkRequest.builder()
                .campaignId(501L)
                .jobId(901L)
                .build();

        CandidateReferralLinkResponseDto response = CandidateReferralLinkResponseDto.builder()
                .referralLinkId(77L)
                .token("ref_new_token_123")
                .shareableUrl("/referral/claim?token=ref_new_token_123")
                .canonicalUrl("http://localhost:8080/referral/claim?token=ref_new_token_123")
                .campaignId(501L)
                .campaignName("Backend Engineers Campaign")
                .companyName("Acme Corp")
                .jobTitle("Senior Java Engineer")
                .rewardHeadline("Earn 750 HCRED")
                .rewardCredits(new BigDecimal("750.00"))
                .defaultShareText("Check out this career opportunity for Senior Java Engineer at Acme Corp!")
                .emailSubject("Opportunity at Acme Corp: Senior Java Engineer")
                .emailBody("Hi, apply through my verified link: http://localhost:8080/referral/claim?token=ref_new_token_123")
                .reusedExisting(false)
                .build();

        when(sharingService.createOrGetReferralLink(nullable(Authentication.class), any(CreateOrGetReferralLinkRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/referrals/candidate-center/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referralLinkId").value(77))
                .andExpect(jsonPath("$.data.token").value("ref_new_token_123"))
                .andExpect(jsonPath("$.data.companyName").value("Acme Corp"))
                .andExpect(jsonPath("$.data.jobTitle").value("Senior Java Engineer"))
                .andExpect(jsonPath("$.data.reusedExisting").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/candidate-center/campaigns/{campaignId}/share-details - Returns sharing drawer details")
    void testGetSharingDetails_Success() throws Exception {
        CandidateReferralLinkResponseDto response = CandidateReferralLinkResponseDto.builder()
                .referralLinkId(88L)
                .token("ref_existing_456")
                .shareableUrl("/referral/claim?token=ref_existing_456")
                .canonicalUrl("http://localhost:8080/referral/claim?token=ref_existing_456")
                .campaignId(502L)
                .campaignName("Product Managers Campaign")
                .companyName("Beta Inc")
                .jobTitle("Product Manager")
                .rewardHeadline("Earn 500 HCRED")
                .rewardCredits(new BigDecimal("500.00"))
                .defaultShareText("Check out this opportunity for Product Manager at Beta Inc!")
                .emailSubject("Opportunity at Beta Inc: Product Manager")
                .reusedExisting(true)
                .build();

        when(sharingService.getSharingDetails(nullable(Authentication.class), eq(502L), isNull()))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/referrals/candidate-center/campaigns/502/share-details")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").value("ref_existing_456"))
                .andExpect(jsonPath("$.data.reusedExisting").value(true));
    }

    // =========================================================================
    // MODULE 75: PROGRESS TRACKER & LIFECYCLE VISUALIZATION ENDPOINTS
    // =========================================================================

    @Test
    @DisplayName("GET /api/v1/referrals/candidate-center/progress/summary - Returns 200 OK with summary metrics")
    void testGetProgressSummary_Success() throws Exception {
        CandidateReferralProgressSummaryDto summary = CandidateReferralProgressSummaryDto.builder()
                .totalReferrals(8)
                .progressing(4)
                .qualifiedOrHired(3)
                .rewardsMaturedOrAvailable(1)
                .build();

        when(progressService.getProgressSummary(nullable(Authentication.class)))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/referrals/candidate-center/progress/summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalReferrals").value(8))
                .andExpect(jsonPath("$.data.progressing").value(4))
                .andExpect(jsonPath("$.data.qualifiedOrHired").value(3))
                .andExpect(jsonPath("$.data.rewardsMaturedOrAvailable").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/candidate-center/progress - Returns 200 OK with paginated referral items")
    void testGetProgressList_Success() throws Exception {
        CandidateReferralProgressItemDto item = CandidateReferralProgressItemDto.builder()
                .submissionId(101L)
                .displayCandidateLabel("A*** S***")
                .companyName("Acme Corp")
                .jobTitle("Principal Architect")
                .currentStageCode("IN_RECRUITMENT")
                .currentStageLabel("Interviewing")
                .rewardStatus("PENDING_MATURATION")
                .rewardCredits(new BigDecimal("1000.00"))
                .build();

        PageImpl<CandidateReferralProgressItemDto> page = new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1);

        when(progressService.getReferralProgressList(nullable(Authentication.class), eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/referrals/candidate-center/progress?stage=ACTIVE&page=0&size=10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].submissionId").value(101))
                .andExpect(jsonPath("$.data.content[0].displayCandidateLabel").value("A*** S***"))
                .andExpect(jsonPath("$.data.content[0].rewardStatus").value("PENDING_MATURATION"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/candidate-center/progress/{submissionId} - Returns 200 OK with full lifecycle detail & milestones")
    void testGetProgressDetail_Success() throws Exception {
        ReferralProgressMilestoneDto m1 = ReferralProgressMilestoneDto.builder()
                .milestoneKey("REFERRAL_RECORDED")
                .title("Referral Recorded")
                .description("Referral successfully received.")
                .status("COMPLETED")
                .stepNumber(1)
                .occurredAt(LocalDateTime.now().minusDays(5))
                .build();

        ReferralProgressMilestoneDto m2 = ReferralProgressMilestoneDto.builder()
                .milestoneKey("APPLICATION_REVIEW")
                .title("Application Review")
                .description("Candidate profile under active review.")
                .status("CURRENT")
                .stepNumber(2)
                .build();

        CandidateReferralProgressItemDto detail = CandidateReferralProgressItemDto.builder()
                .submissionId(202L)
                .displayCandidateLabel("B*** C***")
                .companyName("TechStar Inc")
                .jobTitle("Senior DevOps Engineer")
                .currentStageCode("IN_RECRUITMENT")
                .currentStageLabel("Application Review")
                .rewardStatus("NOT_YET_QUALIFIED")
                .rewardCredits(new BigDecimal("500.00"))
                .rewardDescription("Reward unlocks upon successful hire and maturation.")
                .timeline(List.of(m1, m2))
                .build();

        when(progressService.getReferralProgressDetail(nullable(Authentication.class), eq(202L)))
                .thenReturn(detail);

        mockMvc.perform(get("/api/v1/referrals/candidate-center/progress/202")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.submissionId").value(202))
                .andExpect(jsonPath("$.data.displayCandidateLabel").value("B*** C***"))
                .andExpect(jsonPath("$.data.timeline[0].milestoneKey").value("REFERRAL_RECORDED"))
                .andExpect(jsonPath("$.data.timeline[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.timeline[1].status").value("CURRENT"));
    }
}
