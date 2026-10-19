package com.hyrrapp.modules.recommendation.analytics.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.analytics.dto.*;
import com.hyrrapp.modules.recommendation.analytics.entity.RecommendationMetricSnapshot;
import com.hyrrapp.modules.recommendation.analytics.model.MetricTimeWindow;
import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import com.hyrrapp.modules.recommendation.analytics.service.RecommendationQualityAnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationAnalyticsControllerTest {

    @Mock
    private RecommendationQualityAnalyticsService analyticsService;

    @InjectMocks
    private RecommendationAnalyticsController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        HandlerMethodArgumentResolver authPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return adminPrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(authPrincipalResolver)
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/analytics/overview returns 200 with summary DTO")
    void testGetOverviewEndpoint() throws Exception {
        RecommendationMetricsSummaryDto summary = RecommendationMetricsSummaryDto.builder()
                .timeWindow(MetricTimeWindow.LAST_7_DAYS)
                .totalImpressions(1500L)
                .uniqueUsersExposed(300L)
                .clickThroughRate(9.4)
                .saveRate(3.8)
                .applicationRate(2.1)
                .precisionAtK(0.78)
                .meanReciprocalRank(0.71)
                .ndcgAtK(0.82)
                .sampleStatus(SampleStatus.SUFFICIENT)
                .sampleCount(1500)
                .build();

        when(analyticsService.getOverviewMetrics(any(), any())).thenReturn(summary);

        mockMvc.perform(get("/api/v1/recommendations/analytics/overview")
                        .param("timeWindow", "LAST_7_DAYS")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalImpressions").value(1500))
                .andExpect(jsonPath("$.data.clickThroughRate").value(9.4))
                .andExpect(jsonPath("$.data.sampleStatus").value("SUFFICIENT"));

        verify(analyticsService).getOverviewMetrics(any(), any());
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/analytics/engagement returns 200 with funnel details")
    void testGetEngagementEndpoint() throws Exception {
        EngagementMetricsDto engagement = EngagementMetricsDto.builder()
                .totalImpressions(1000L)
                .totalClicks(90L)
                .clickThroughRate(9.0)
                .saveRate(4.0)
                .dismissalRate(1.5)
                .applicationCompletionRate(25.0)
                .sampleStatus(SampleStatus.SUFFICIENT)
                .build();

        when(analyticsService.getEngagementMetrics(any(), any())).thenReturn(engagement);

        mockMvc.perform(get("/api/v1/recommendations/analytics/engagement")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalClicks").value(90))
                .andExpect(jsonPath("$.data.clickThroughRate").value(9.0));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/analytics/quality returns 200 with ranking metrics")
    void testGetQualityEndpoint() throws Exception {
        QualityEvaluationMetricsDto quality = QualityEvaluationMetricsDto.builder()
                .evalK(5)
                .precisionAtK(0.80)
                .meanReciprocalRank(0.75)
                .ndcgAtK(0.85)
                .catalogCoverage(55.0)
                .intraListDiversity(0.72)
                .freshnessRate7d(88.0)
                .sampleStatus(SampleStatus.SUFFICIENT)
                .build();

        when(analyticsService.getQualityEvaluationMetrics(any(), any())).thenReturn(quality);

        mockMvc.perform(get("/api/v1/recommendations/analytics/quality")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.evalK").value(5))
                .andExpect(jsonPath("$.data.precisionAtK").value(0.80))
                .andExpect(jsonPath("$.data.ndcgAtK").value(0.85));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/analytics/catalog returns 200 with metric definitions")
    void testGetCatalogEndpoint() throws Exception {
        MetricDefinitionDto def = MetricDefinitionDto.builder()
                .metricCode("CTR")
                .name("Click-Through Rate")
                .category("ENGAGEMENT")
                .build();

        when(analyticsService.getMetricCatalog()).thenReturn(List.of(def));

        mockMvc.perform(get("/api/v1/recommendations/analytics/catalog")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].metricCode").value("CTR"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/analytics/company/{companyId} returns 200 for company admin")
    void testGetCompanyMetricsEndpoint() throws Exception {
        CompanyRecommendationMetricsDto companyDto = CompanyRecommendationMetricsDto.builder()
                .companyId(42L)
                .companyName("Starlight Financial")
                .totalJobImpressions(800L)
                .totalJobClicks(64L)
                .clickThroughRate(8.0)
                .build();

        when(analyticsService.getCompanyRecommendationMetrics(any(), eq(42L), any())).thenReturn(companyDto);

        mockMvc.perform(get("/api/v1/recommendations/analytics/company/42")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(42))
                .andExpect(jsonPath("$.data.clickThroughRate").value(8.0));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/analytics/snapshot returns 200 with created snapshot")
    void testSnapshotCaptureEndpoint() throws Exception {
        RecommendationMetricSnapshot snapshot = RecommendationMetricSnapshot.builder()
                .id(1L)
                .snapshotDate(LocalDate.now())
                .category("ALL")
                .totalImpressions(2500L)
                .ctr(9.2)
                .build();

        when(analyticsService.captureDailySnapshot(any(), any(), any(), any(), any())).thenReturn(snapshot);

        mockMvc.perform(post("/api/v1/recommendations/analytics/snapshot")
                        .param("category", "ALL")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalImpressions").value(2500));
    }
}
