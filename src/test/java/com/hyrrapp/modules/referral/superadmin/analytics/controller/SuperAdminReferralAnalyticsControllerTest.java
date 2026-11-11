package com.hyrrapp.modules.referral.superadmin.analytics.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.referral.superadmin.analytics.dto.*;
import com.hyrrapp.modules.referral.superadmin.analytics.service.ReferralPerformanceAnalyticsService;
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
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SuperAdminReferralAnalyticsControllerTest {

    @Mock
    private ReferralPerformanceAnalyticsService analyticsService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private SuperAdminReferralAnalyticsController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(new ByteArrayHttpMessageConverter(), new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("GET /overview: Returns high-level KPI overview")
    void testGetOverview_Returns200() throws Exception {
        ReferralAnalyticsOverviewDto dto = ReferralAnalyticsOverviewDto.builder()
                .totalReferrals(42)
                .totalQualified(20)
                .totalHired(5)
                .overallConversionRate(11.9)
                .totalCreditsAwarded(new BigDecimal("2500.00"))
                .build();

        when(analyticsService.getOverview(any(), any())).thenReturn(dto);

        mockMvc.perform(get("/api/v1/superadmin/referrals/analytics/overview")
                        .param("companyId", "10")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalReferrals").value(42))
                .andExpect(jsonPath("$.data.overallConversionRate").value(11.9));
    }

    @Test
    @DisplayName("GET /funnel: Returns 5-stage conversion funnel")
    void testGetFunnel_Returns200() throws Exception {
        ReferralConversionFunnelDto funnel = ReferralConversionFunnelDto.builder()
                .totalSubmissions(100)
                .totalHired(15)
                .overallFunnelConversionRate(15.0)
                .stages(List.of(
                        ReferralFunnelStageDto.builder().stageOrder(1).stageName("SUBMITTED").count(100).build(),
                        ReferralFunnelStageDto.builder().stageOrder(2).stageName("APPLICATION_LINKED").count(80).build(),
                        ReferralFunnelStageDto.builder().stageOrder(3).stageName("QUALIFIED").count(50).build(),
                        ReferralFunnelStageDto.builder().stageOrder(4).stageName("HIRED").count(15).build(),
                        ReferralFunnelStageDto.builder().stageOrder(5).stageName("REWARDED").count(15).build()
                ))
                .build();

        when(analyticsService.getConversionFunnel(any(), any())).thenReturn(funnel);

        mockMvc.perform(get("/api/v1/superadmin/referrals/analytics/funnel")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSubmissions").value(100))
                .andExpect(jsonPath("$.data.stages").isArray())
                .andExpect(jsonPath("$.data.stages[0].stageName").value("SUBMITTED"));
    }

    @Test
    @DisplayName("GET /distribution: Returns status distribution breakdown")
    void testGetDistribution_Returns200() throws Exception {
        ReferralStatusDistributionDto dist = ReferralStatusDistributionDto.builder()
                .totalReferrals(50)
                .statusBreakdown(List.of(
                        StatusDistributionItemDto.builder().statusCode("SUBMITTED").count(20).percentage(40.0).build(),
                        StatusDistributionItemDto.builder().statusCode("ACCEPTED").count(30).percentage(60.0).build()
                ))
                .build();

        when(analyticsService.getStatusDistribution(any(), any())).thenReturn(dist);

        mockMvc.perform(get("/api/v1/superadmin/referrals/analytics/distribution")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalReferrals").value(50))
                .andExpect(jsonPath("$.data.statusBreakdown[0].statusCode").value("SUBMITTED"));
    }

    @Test
    @DisplayName("GET /trends: Returns time-bucketed trend points")
    void testGetTrends_Returns200() throws Exception {
        ReferralPerformanceTrendDto trends = ReferralPerformanceTrendDto.builder()
                .interval("DAILY")
                .totalPeriods(1)
                .points(List.of(
                        TrendPointDto.builder().periodLabel("2026-11-09").submissionsCount(10).qualifiedCount(5).build()
                ))
                .build();

        when(analyticsService.getTrends(any(), any())).thenReturn(trends);

        mockMvc.perform(get("/api/v1/superadmin/referrals/analytics/trends")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interval").value("DAILY"))
                .andExpect(jsonPath("$.data.points[0].periodLabel").value("2026-11-09"));
    }

    @Test
    @DisplayName("GET /campaigns: Returns paginated campaign performance")
    void testGetCampaigns_Returns200() throws Exception {
        CampaignPerformanceDto camp = CampaignPerformanceDto.builder()
                .campaignId(101L)
                .campaignName("Backend Engineers")
                .companyName("Acme Corp")
                .totalReferrals(25)
                .hiredReferrals(3)
                .conversionRate(12.0)
                .build();

        when(analyticsService.getCampaignPerformance(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(camp), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/superadmin/referrals/analytics/campaigns")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].campaignId").value(101))
                .andExpect(jsonPath("$.data.content[0].campaignName").value("Backend Engineers"));
    }

    @Test
    @DisplayName("GET /referrers: Returns top referrer velocity rankings")
    void testGetReferrers_Returns200() throws Exception {
        ReferrerPerformanceDto ref = ReferrerPerformanceDto.builder()
                .referrerUserId(88L)
                .maskedReferrerName("S*** C***")
                .totalReferrals(12)
                .totalCreditsEarned(new BigDecimal("1500.00"))
                .build();

        when(analyticsService.getReferrerPerformance(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(ref), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/superadmin/referrals/analytics/referrers")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].referrerUserId").value(88))
                .andExpect(jsonPath("$.data.content[0].maskedReferrerName").value("S*** C***"));
    }

    @Test
    @DisplayName("GET /credits: Returns Hirr Credits ledger movements and position balances")
    void testGetCredits_Returns200() throws Exception {
        HirrCreditsAnalyticsDto credits = HirrCreditsAnalyticsDto.builder()
                .creditsAwarded(new BigDecimal("5000.00"))
                .creditsRedeemed(new BigDecimal("1000.00"))
                .totalAvailableBalance(new BigDecimal("4000.00"))
                .activeWalletsCount(25)
                .build();

        when(analyticsService.getCreditAnalytics(any(), any())).thenReturn(credits);

        mockMvc.perform(get("/api/v1/superadmin/referrals/analytics/credits")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creditsAwarded").value(5000.00))
                .andExpect(jsonPath("$.data.totalAvailableBalance").value(4000.00));
    }

    @Test
    @DisplayName("POST /export: Generates and streams export report with headers")
    void testExportReport_Returns200WithFile() throws Exception {
        AnalyticsExportResultDto result = AnalyticsExportResultDto.builder()
                .fileName("referral_analytics_funnel_20261109.csv")
                .contentType("text/csv; charset=UTF-8")
                .content("Stage,Count\nSubmitted,10".getBytes(StandardCharsets.UTF_8))
                .recordCount(1)
                .checksumSha256("abc123def456")
                .build();

        when(analyticsService.exportReport(any(), any())).thenReturn(result);

        AnalyticsExportRequestDto req = AnalyticsExportRequestDto.builder()
                .reportType("FUNNEL")
                .format("CSV")
                .build();

        mockMvc.perform(post("/api/v1/superadmin/referrals/analytics/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"referral_analytics_funnel_20261109.csv\""))
                .andExpect(header().string("X-Record-Count", "1"))
                .andExpect(header().string("X-Checksum-SHA256", "abc123def456"))
                .andExpect(content().string("Stage,Count\nSubmitted,10"));
    }
}

