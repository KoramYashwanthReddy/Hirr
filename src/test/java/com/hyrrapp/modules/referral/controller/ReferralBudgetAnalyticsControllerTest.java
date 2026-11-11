package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.budget.dto.AllocateCampaignBudgetRequest;
import com.hyrrapp.modules.referral.budget.dto.CampaignBudgetDto;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.service.ReferralBudgetAnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 80: Referral Budget & Analytics Controller Tests")
class ReferralBudgetAnalyticsControllerTest {

    @Mock
    private ReferralBudgetAnalyticsService budgetAnalyticsService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        ReferralBudgetAnalyticsController controller = new ReferralBudgetAnalyticsController(budgetAnalyticsService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("GET /overview returns 200 with company budget overview")
    void shouldReturnCompanyBudgetOverview() throws Exception {
        CompanyReferralBudgetOverviewDto overview = CompanyReferralBudgetOverviewDto.builder()
                .companyId(10L)
                .currency("USD")
                .totalFundedBalance(BigDecimal.valueOf(10000))
                .allocatedBudget(BigDecimal.valueOf(5000))
                .availableBudget(BigDecimal.valueOf(5000))
                .reservedBudget(BigDecimal.valueOf(1200))
                .consumedBudget(BigDecimal.valueOf(800))
                .totalCreditRewardsIssued(BigDecimal.valueOf(800))
                .pendingCreditRewards(BigDecimal.valueOf(1200))
                .reversedCreditRewards(BigDecimal.ZERO)
                .activeCampaignsCount(3)
                .totalCampaignsCount(5)
                .totalAttributedReferrals(25)
                .totalHiredReferrals(4)
                .generatedAt(LocalDateTime.now())
                .build();

        when(budgetAnalyticsService.getCompanyBudgetOverview(any(), any(), anyString()))
                .thenReturn(overview);

        mockMvc.perform(get("/api/v1/referrals/budget-analytics/overview")
                        .param("companyId", "10")
                        .param("currency", "USD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(10))
                .andExpect(jsonPath("$.data.totalFundedBalance").value(10000))
                .andExpect(jsonPath("$.data.allocatedBudget").value(5000))
                .andExpect(jsonPath("$.data.activeCampaignsCount").value(3))
                .andExpect(jsonPath("$.data.totalHiredReferrals").value(4));
    }

    @Test
    @DisplayName("GET /campaigns returns 200 with paginated performance DTOs")
    void shouldReturnCampaignsPerformancePage() throws Exception {
        CampaignBudgetPerformanceDto item = CampaignBudgetPerformanceDto.builder()
                .campaignId(101L)
                .campaignCode("ENG-Q1")
                .campaignName("Engineering Q1 2026")
                .status(ReferralCampaignStatus.ACTIVE)
                .allocatedBudget(BigDecimal.valueOf(2500))
                .reservedAmount(BigDecimal.valueOf(500))
                .consumedAmount(BigDecimal.valueOf(1000))
                .availableBudget(BigDecimal.valueOf(1000))
                .defaultCreditReward(BigDecimal.valueOf(500))
                .maxCreditRewardCap(BigDecimal.valueOf(2500))
                .bountyAmount(BigDecimal.valueOf(500))
                .attributedReferralsCount(15)
                .applicationsCount(12)
                .screeningCount(8)
                .interviewCount(5)
                .offerCount(3)
                .hiredCount(2)
                .hiringConversionRate(13.3)
                .creditsIssued(BigDecimal.valueOf(1000))
                .efficiencyCreditsPerHire(BigDecimal.valueOf(500))
                .canModifyRewardTerms(false)
                .build();

        PageImpl<CampaignBudgetPerformanceDto> page = new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1);

        when(budgetAnalyticsService.listCampaignsPerformance(any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/referrals/budget-analytics/campaigns")
                        .param("companyId", "10")
                        .param("search", "ENG")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].campaignId").value(101))
                .andExpect(jsonPath("$.data.content[0].campaignCode").value("ENG-Q1"))
                .andExpect(jsonPath("$.data.content[0].hiredCount").value(2))
                .andExpect(jsonPath("$.data.content[0].canModifyRewardTerms").value(false));
    }

    @Test
    @DisplayName("GET /campaigns/{campaignId} returns 200 with campaign performance details")
    void shouldReturnSingleCampaignPerformance() throws Exception {
        CampaignBudgetPerformanceDto detail = CampaignBudgetPerformanceDto.builder()
                .campaignId(102L)
                .campaignCode("DES-2026")
                .campaignName("Product Design 2026")
                .status(ReferralCampaignStatus.ACTIVE)
                .allocatedBudget(BigDecimal.valueOf(1500))
                .availableBudget(BigDecimal.valueOf(1500))
                .canModifyRewardTerms(true)
                .build();

        when(budgetAnalyticsService.getCampaignPerformance(any(), any(), eq(102L), any(), any()))
                .thenReturn(detail);

        mockMvc.perform(get("/api/v1/referrals/budget-analytics/campaigns/102")
                        .param("companyId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.campaignId").value(102))
                .andExpect(jsonPath("$.data.campaignCode").value("DES-2026"))
                .andExpect(jsonPath("$.data.canModifyRewardTerms").value(true));
    }

    @Test
    @DisplayName("GET /campaigns/{campaignId}/allocations returns 200 with allocation list")
    void shouldReturnCampaignAllocations() throws Exception {
        CampaignAllocationHistoryItemDto historyItem = CampaignAllocationHistoryItemDto.builder()
                .id(1L)
                .campaignId(101L)
                .allocationType(BudgetAllocationType.INITIAL_ALLOCATION.name())
                .amount(BigDecimal.valueOf(2000))
                .allocatedByUserId(100L)
                .allocatedByUserName("Recruiter Jane")
                .createdAt(LocalDateTime.now())
                .notes("Initial pool allocation")
                .build();

        when(budgetAnalyticsService.getCampaignAllocations(any(), any(), eq(101L)))
                .thenReturn(List.of(historyItem));

        mockMvc.perform(get("/api/v1/referrals/budget-analytics/campaigns/101/allocations")
                        .param("companyId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].allocationType").value("INITIAL_ALLOCATION"))
                .andExpect(jsonPath("$.data[0].amount").value(2000));
    }

    @Test
    @DisplayName("POST /campaigns/{campaignId}/allocate returns 200 with updated budget")
    void shouldAllocateCampaignBudget() throws Exception {
        AllocateCampaignBudgetRequest request = new AllocateCampaignBudgetRequest();
        request.setAmount(BigDecimal.valueOf(500));
        request.setNotes("Quarterly bonus pool");

        CampaignBudgetDto updatedBudget = CampaignBudgetDto.builder()
                .id(1L)
                .campaignId(101L)
                .companyId(10L)
                .allocatedBudget(BigDecimal.valueOf(2500))
                .reservedAmount(BigDecimal.ZERO)
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(BigDecimal.valueOf(2500))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(budgetAnalyticsService.allocateCampaignBudget(any(), any(), eq(101L), any(AllocateCampaignBudgetRequest.class)))
                .thenReturn(updatedBudget);

        mockMvc.perform(post("/api/v1/referrals/budget-analytics/campaigns/101/allocate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Campaign budget allocated successfully"))
                .andExpect(jsonPath("$.data.campaignId").value(101))
                .andExpect(jsonPath("$.data.allocatedBudget").value(2500));
    }

    @Test
    @DisplayName("POST /campaigns/{campaignId}/reward-config updates terms when eligible")
    void shouldUpdateCampaignRewardConfig() throws Exception {
        CampaignRewardConfigUpdateRequest request = new CampaignRewardConfigUpdateRequest();
        request.setDefaultCreditReward(BigDecimal.valueOf(750));
        request.setMaxCreditRewardCap(BigDecimal.valueOf(3000));
        request.setBountyAmount(BigDecimal.valueOf(750));
        request.setNotes("Adjusting reward for competitive hiring");

        CampaignBudgetPerformanceDto updated = CampaignBudgetPerformanceDto.builder()
                .campaignId(102L)
                .campaignCode("DES-2026")
                .defaultCreditReward(BigDecimal.valueOf(750))
                .maxCreditRewardCap(BigDecimal.valueOf(3000))
                .bountyAmount(BigDecimal.valueOf(750))
                .canModifyRewardTerms(true)
                .build();

        when(budgetAnalyticsService.updateCampaignRewardConfig(any(), any(), eq(102L), any(CampaignRewardConfigUpdateRequest.class)))
                .thenReturn(updated);

        mockMvc.perform(post("/api/v1/referrals/budget-analytics/campaigns/102/reward-config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Campaign reward configuration updated successfully"))
                .andExpect(jsonPath("$.data.defaultCreditReward").value(750))
                .andExpect(jsonPath("$.data.maxCreditRewardCap").value(3000));
    }

    @Test
    @DisplayName("POST /campaigns/{campaignId}/reward-config returns 400 when referrals exist (immutable terms)")
    void shouldRejectRewardConfigUpdateWhenReferralsExist() throws Exception {
        CampaignRewardConfigUpdateRequest request = new CampaignRewardConfigUpdateRequest();
        request.setDefaultCreditReward(BigDecimal.valueOf(800));

        when(budgetAnalyticsService.updateCampaignRewardConfig(any(), any(), eq(101L), any(CampaignRewardConfigUpdateRequest.class)))
                .thenThrow(new ReferralDomainException(
                        "REF-CAMP-003",
                        ReferralErrorCode.REFERRAL_POLICY_VIOLATION.name(),
                        "Reward configuration cannot be modified once referrals have been submitted under this campaign"));

        mockMvc.perform(post("/api/v1/referrals/budget-analytics/campaigns/101/reward-config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /comparison returns 200 with comparative summary")
    void shouldReturnCampaignComparison() throws Exception {
        CampaignComparisonSummaryDto summary = CampaignComparisonSummaryDto.builder()
                .topPerformingCampaignId(101L)
                .topConvertingCampaignId(101L)
                .mostCostEffectiveCampaignId(102L)
                .campaigns(Collections.emptyList())
                .generatedAt(LocalDateTime.now())
                .build();

        when(budgetAnalyticsService.compareCampaigns(any(), any(), anyList()))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/referrals/budget-analytics/comparison")
                        .param("companyId", "10")
                        .param("campaignIds", "101,102"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.topPerformingCampaignId").value(101))
                .andExpect(jsonPath("$.data.topConvertingCampaignId").value(101))
                .andExpect(jsonPath("$.data.mostCostEffectiveCampaignId").value(102));
    }

    @Test
    @DisplayName("GET /campaigns/{campaignId} returns 404 when campaign not found")
    void shouldReturn404WhenCampaignNotFound() throws Exception {
        when(budgetAnalyticsService.getCampaignPerformance(any(), any(), eq(999L), any(), any()))
                .thenThrow(new ReferralNotFoundException("Referral campaign", 999L));

        mockMvc.perform(get("/api/v1/referrals/budget-analytics/campaigns/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }
}
