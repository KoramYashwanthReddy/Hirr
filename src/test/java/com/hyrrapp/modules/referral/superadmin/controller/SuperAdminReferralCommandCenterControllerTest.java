package com.hyrrapp.modules.referral.superadmin.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.superadmin.dto.*;
import com.hyrrapp.modules.referral.superadmin.service.SuperAdminReferralCommandCenterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 82: Super Admin Referral Command Center Controller Tests")
class SuperAdminReferralCommandCenterControllerTest {

    @Mock
    private SuperAdminReferralCommandCenterService commandCenterService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        SuperAdminReferralCommandCenterController controller =
                new SuperAdminReferralCommandCenterController(commandCenterService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("Class-level security enforces SUPER_ADMIN or REFERRAL_SYSTEM_READ authority")
    void shouldEnforceSuperAdminSecurityAnnotation() {
        PreAuthorize preAuth = SuperAdminReferralCommandCenterController.class.getAnnotation(PreAuthorize.class);
        assertThat(preAuth).isNotNull();
        assertThat(preAuth.value()).contains("hasRole('SUPER_ADMIN')");
        assertThat(preAuth.value()).contains("hasAuthority('REFERRAL_SYSTEM_READ')");
    }

    @Test
    @DisplayName("GET /overview returns 200 with platform referral command center metrics")
    void shouldReturnCommandCenterOverview() throws Exception {
        SuperAdminReferralOverviewDto mockOverview = SuperAdminReferralOverviewDto.builder()
                .referralMetrics(SuperAdminReferralOverviewDto.ReferralMetricSummaryDto.builder()
                        .totalReferrals(200L)
                        .periodReferrals(60L)
                        .activeInPipeline(45L)
                        .hiredCount(40L)
                        .disqualifiedCount(20L)
                        .conversionRatePercent(20.0)
                        .build())
                .campaignMetrics(SuperAdminReferralOverviewDto.CampaignMetricSummaryDto.builder()
                        .totalCampaigns(15L)
                        .activeCampaigns(8L)
                        .draftCampaigns(3L)
                        .pausedCampaigns(2L)
                        .closedCampaigns(2L)
                        .totalCampaignVolume(200L)
                        .build())
                .financialMetrics(SuperAdminReferralOverviewDto.FinancialCreditSummaryDto.builder()
                        .totalCreditsIssued(new BigDecimal("75000.00"))
                        .periodCreditsIssued(new BigDecimal("15000.00"))
                        .creditsMatured(new BigDecimal("50000.00"))
                        .creditsReserved(new BigDecimal("10000.00"))
                        .creditsConsumed(new BigDecimal("20000.00"))
                        .creditsExpired(new BigDecimal("1500.00"))
                        .creditsReversed(new BigDecimal("500.00"))
                        .unit("HC")
                        .build())
                .rewardEligibilityMetrics(SuperAdminReferralOverviewDto.RewardEligibilitySummaryDto.builder()
                        .eligibleRewardsCount(25L)
                        .settledRewardsCount(40L)
                        .pendingRewardsCount(50L)
                        .forfeitedRewardsCount(8L)
                        .build())
                .pipelineOutcomes(SuperAdminReferralOverviewDto.PipelineOutcomeSummaryDto.builder()
                        .inProgressCount(35L)
                        .qualifiedCount(10L)
                        .hiredCount(40L)
                        .terminalCount(68L)
                        .build())
                .operationalExceptions(SuperAdminReferralOverviewDto.OperationalExceptionsSummaryDto.builder()
                        .activeQuarantines(2L)
                        .attributionConflicts(1L)
                        .redemptionRecoveryCases(1L)
                        .totalExceptionsCount(4L)
                        .systemHealth("DEGRADED")
                        .build())
                .quickLinks(List.of(
                        SuperAdminReferralOverviewDto.AdminQuickLinkDto.builder()
                                .title("Review Queue")
                                .path("/app/admin/referral/review-queue.html")
                                .category("OPERATIONS")
                                .build()
                ))
                .filterWindow(SuperAdminReferralOverviewDto.DateRangeFilterDto.builder()
                        .preset("30d")
                        .build())
                .generatedAt(LocalDateTime.now())
                .build();

        when(commandCenterService.getCommandCenterOverview(any(), any(), eq("30d"))).thenReturn(mockOverview);

        mockMvc.perform(get("/api/v1/superadmin/referrals/command-center/overview")
                        .param("preset", "30d")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referralMetrics.totalReferrals").value(200))
                .andExpect(jsonPath("$.data.referralMetrics.periodReferrals").value(60))
                .andExpect(jsonPath("$.data.referralMetrics.conversionRatePercent").value(20.0))
                .andExpect(jsonPath("$.data.financialMetrics.unit").value("HC"))
                .andExpect(jsonPath("$.data.financialMetrics.totalCreditsIssued").value(75000.00))
                .andExpect(jsonPath("$.data.operationalExceptions.systemHealth").value("DEGRADED"))
                .andExpect(jsonPath("$.data.quickLinks[0].path").value("/app/admin/referral/review-queue.html"));
    }

    @Test
    @DisplayName("GET /trends returns 200 with time series trend points")
    void shouldReturnActivityTrends() throws Exception {
        ReferralTrendPointDto point = ReferralTrendPointDto.builder()
                .date(LocalDate.of(2026, 11, 1))
                .referralCount(12L)
                .creditsIssued(new BigDecimal("1200.00"))
                .hiredCount(3L)
                .build();

        when(commandCenterService.getActivityTrends(any(), any(), eq(7))).thenReturn(List.of(point));

        mockMvc.perform(get("/api/v1/superadmin/referrals/command-center/trends")
                        .param("days", "7")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].date").value("2026-11-01"))
                .andExpect(jsonPath("$.data[0].referralCount").value(12))
                .andExpect(jsonPath("$.data[0].creditsIssued").value(1200.00))
                .andExpect(jsonPath("$.data[0].hiredCount").value(3));
    }

    @Test
    @DisplayName("GET /lifecycle-breakdown returns 200 with status and lifecycle states")
    void shouldReturnLifecycleBreakdown() throws Exception {
        ReferralLifecycleBreakdownDto breakdown = ReferralLifecycleBreakdownDto.builder()
                .totalReferrals(100L)
                .statusBreakdown(List.of(
                        ReferralLifecycleBreakdownDto.StatusCountDto.builder()
                                .status("SUBMITTED")
                                .displayName("Submitted")
                                .count(60L)
                                .percentage(60.0)
                                .build()
                ))
                .lifecycleBreakdown(List.of(
                        ReferralLifecycleBreakdownDto.LifecycleCountDto.builder()
                                .lifecycleState("COMPLETED")
                                .displayName("Completed")
                                .count(25L)
                                .percentage(25.0)
                                .terminal(true)
                                .build()
                ))
                .build();

        when(commandCenterService.getLifecycleBreakdown()).thenReturn(breakdown);

        mockMvc.perform(get("/api/v1/superadmin/referrals/command-center/lifecycle-breakdown")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalReferrals").value(100))
                .andExpect(jsonPath("$.data.statusBreakdown[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.lifecycleBreakdown[0].lifecycleState").value("COMPLETED"))
                .andExpect(jsonPath("$.data.lifecycleBreakdown[0].terminal").value(true));
    }

    @Test
    @DisplayName("GET /campaigns-summary returns 200 with campaign statistics")
    void shouldReturnCampaignSummary() throws Exception {
        SuperAdminCampaignSummaryDto summary = SuperAdminCampaignSummaryDto.builder()
                .totalCampaigns(10L)
                .activeCampaigns(6L)
                .draftCampaigns(2L)
                .pausedCampaigns(1L)
                .closedCampaigns(1L)
                .averageCreditReward(new BigDecimal("250.00"))
                .statusDistribution(Map.of("ACTIVE", 6L, "DRAFT", 2L))
                .topCampaigns(List.of(
                        SuperAdminCampaignSummaryDto.TopCampaignItemDto.builder()
                                .campaignId(1L)
                                .campaignCode("CAMP-ENG-2026")
                                .name("Engineering Spring Campaign")
                                .companyId(5L)
                                .status("ACTIVE")
                                .creditReward(new BigDecimal("500.00"))
                                .referralCount(45L)
                                .build()
                ))
                .build();

        when(commandCenterService.getCampaignSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/superadmin/referrals/command-center/campaigns-summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalCampaigns").value(10))
                .andExpect(jsonPath("$.data.activeCampaigns").value(6))
                .andExpect(jsonPath("$.data.topCampaigns[0].campaignCode").value("CAMP-ENG-2026"));
    }

    @Test
    @DisplayName("GET /ledger-summary returns 200 with authoritative ledger aggregates")
    void shouldReturnCreditLedgerSummary() throws Exception {
        CreditLedgerSummaryDto summary = CreditLedgerSummaryDto.builder()
                .totalCreditsAwarded(new BigDecimal("100000.00"))
                .totalCreditsMatured(new BigDecimal("80000.00"))
                .totalCreditsReserved(new BigDecimal("15000.00"))
                .totalCreditsConsumed(new BigDecimal("25000.00"))
                .totalCreditsExpired(new BigDecimal("2000.00"))
                .totalCreditsReversed(new BigDecimal("1000.00"))
                .netCirculatingCredits(new BigDecimal("72000.00"))
                .totalTransactionsCount(450L)
                .unit("HC")
                .breakdownByType(Collections.emptyList())
                .build();

        when(commandCenterService.getCreditLedgerSummary(any(), any())).thenReturn(summary);

        mockMvc.perform(get("/api/v1/superadmin/referrals/command-center/ledger-summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.unit").value("HC"))
                .andExpect(jsonPath("$.data.totalCreditsAwarded").value(100000.00))
                .andExpect(jsonPath("$.data.netCirculatingCredits").value(72000.00));
    }

    @Test
    @DisplayName("GET /operational-exceptions returns 200 with exception counts and data minimization")
    void shouldReturnOperationalExceptions() throws Exception {
        OperationalExceptionsDetailDto detail = OperationalExceptionsDetailDto.builder()
                .activeQuarantinesCount(2L)
                .pendingConflictsCount(1L)
                .activeRecoveryCasesCount(1L)
                .totalExceptionsCount(4L)
                .systemHealth("DEGRADED")
                .recentQuarantines(List.of(
                        OperationalExceptionsDetailDto.QuarantineSummaryItemDto.builder()
                                .id(101L)
                                .quarantineUuid("QUAR-001")
                                .entityType("REFERRAL_SUBMISSION")
                                .recordId(501L)
                                .companyId(12L)
                                .defectCategory("DUPLICATE_CANDIDATE")
                                .defectDescription("Duplicate email in window")
                                .remediationStatus("UNRESOLVED")
                                .quarantinedAt(LocalDateTime.now())
                                .build()
                ))
                .recentConflicts(Collections.emptyList())
                .recentRecoveryCases(Collections.emptyList())
                .build();

        when(commandCenterService.getOperationalExceptions()).thenReturn(detail);

        mockMvc.perform(get("/api/v1/superadmin/referrals/command-center/operational-exceptions")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activeQuarantinesCount").value(2))
                .andExpect(jsonPath("$.data.systemHealth").value("DEGRADED"))
                .andExpect(jsonPath("$.data.recentQuarantines[0].quarantineUuid").value("QUAR-001"));
    }
}
