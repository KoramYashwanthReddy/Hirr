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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CompanyReferralAnalyticsControllerTest {

    @Mock
    private ReferralPerformanceAnalyticsService analyticsService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private CompanyReferralAnalyticsController controller;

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
    @DisplayName("GET /overview: Scopes query to specific company tenant")
    void testGetCompanyOverview_Success() throws Exception {
        ReferralAnalyticsOverviewDto dto = ReferralAnalyticsOverviewDto.builder()
                .totalReferrals(15)
                .totalQualified(10)
                .totalHired(2)
                .overallConversionRate(13.3)
                .build();

        when(analyticsService.getOverview(any(), argThat(f -> f.getCompanyId() != null && f.getCompanyId().equals(42L))))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/company/42/referrals/analytics/overview")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalReferrals").value(15))
                .andExpect(jsonPath("$.data.overallConversionRate").value(13.3));
    }

    @Test
    @DisplayName("GET /funnel: Scopes funnel progression to specific company tenant")
    void testGetCompanyFunnel_Success() throws Exception {
        ReferralConversionFunnelDto funnel = ReferralConversionFunnelDto.builder()
                .totalSubmissions(25)
                .totalHired(5)
                .overallFunnelConversionRate(20.0)
                .build();

        when(analyticsService.getConversionFunnel(any(), argThat(f -> f.getCompanyId() != null && f.getCompanyId().equals(42L))))
                .thenReturn(funnel);

        mockMvc.perform(get("/api/v1/company/42/referrals/analytics/funnel")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSubmissions").value(25))
                .andExpect(jsonPath("$.data.overallFunnelConversionRate").value(20.0));
    }

    @Test
    @DisplayName("GET /distribution: Scopes status distribution to specific company tenant")
    void testGetCompanyDistribution_Success() throws Exception {
        ReferralStatusDistributionDto dist = ReferralStatusDistributionDto.builder()
                .totalReferrals(10)
                .statusBreakdown(List.of(StatusDistributionItemDto.builder().statusCode("SUBMITTED").count(10).percentage(100.0).build()))
                .build();

        when(analyticsService.getStatusDistribution(any(), argThat(f -> f.getCompanyId() != null && f.getCompanyId().equals(42L))))
                .thenReturn(dist);

        mockMvc.perform(get("/api/v1/company/42/referrals/analytics/distribution")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalReferrals").value(10));
    }

    @Test
    @DisplayName("GET /trends: Scopes performance trends to specific company tenant")
    void testGetCompanyTrends_Success() throws Exception {
        ReferralPerformanceTrendDto trends = ReferralPerformanceTrendDto.builder()
                .interval("DAILY")
                .totalPeriods(1)
                .points(List.of(TrendPointDto.builder().periodLabel("2026-11-09").submissionsCount(5).build()))
                .build();

        when(analyticsService.getTrends(any(), argThat(f -> f.getCompanyId() != null && f.getCompanyId().equals(42L))))
                .thenReturn(trends);

        mockMvc.perform(get("/api/v1/company/42/referrals/analytics/trends")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.points[0].submissionsCount").value(5));
    }

    @Test
    @DisplayName("GET /campaigns: Returns paginated company campaign performance")
    void testGetCompanyCampaigns_Success() throws Exception {
        CampaignPerformanceDto camp = CampaignPerformanceDto.builder()
                .campaignId(101L)
                .campaignName("Backend Engineers")
                .totalReferrals(15)
                .build();

        when(analyticsService.getCampaignPerformance(any(), argThat(f -> f.getCompanyId() != null && f.getCompanyId().equals(42L)), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(camp), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/company/42/referrals/analytics/campaigns")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].campaignId").value(101));
    }

    @Test
    @DisplayName("GET /referrers: Returns paginated company referrers")
    void testGetCompanyReferrers_Success() throws Exception {
        ReferrerPerformanceDto ref = ReferrerPerformanceDto.builder()
                .referrerUserId(88L)
                .maskedReferrerName("S*** C***")
                .totalReferrals(8)
                .build();

        when(analyticsService.getReferrerPerformance(any(), argThat(f -> f.getCompanyId() != null && f.getCompanyId().equals(42L)), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(ref), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/company/42/referrals/analytics/referrers")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].referrerUserId").value(88));
    }

    @Test
    @DisplayName("GET /credits: Returns company credit analytics")
    void testGetCompanyCredits_Success() throws Exception {
        HirrCreditsAnalyticsDto credits = HirrCreditsAnalyticsDto.builder()
                .creditsAwarded(new BigDecimal("1500.00"))
                .totalAvailableBalance(new BigDecimal("1000.00"))
                .build();

        when(analyticsService.getCreditAnalytics(any(), argThat(f -> f.getCompanyId() != null && f.getCompanyId().equals(42L))))
                .thenReturn(credits);

        mockMvc.perform(get("/api/v1/company/42/referrals/analytics/credits")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creditsAwarded").value(1500.00));
    }

    @Test
    @DisplayName("POST /export: Enforces path companyId into export request")
    void testExportCompanyReport_Success() throws Exception {
        AnalyticsExportResultDto result = AnalyticsExportResultDto.builder()
                .fileName("referral_analytics_overview_company42.csv")
                .contentType("text/csv; charset=UTF-8")
                .content("Metric,Value\nTotal,15".getBytes(StandardCharsets.UTF_8))
                .recordCount(1)
                .checksumSha256("sha256checksum")
                .build();

        when(analyticsService.exportReport(any(), argThat(r -> r.getCompanyId() != null && r.getCompanyId().equals(42L))))
                .thenReturn(result);

        AnalyticsExportRequestDto req = AnalyticsExportRequestDto.builder()
                .reportType("OVERVIEW")
                .format("CSV")
                .build();

        mockMvc.perform(post("/api/v1/company/42/referrals/analytics/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"referral_analytics_overview_company42.csv\""))
                .andExpect(content().string("Metric,Value\nTotal,15"));
    }
}

