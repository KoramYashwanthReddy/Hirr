package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.RecommendationTrackingController;
import com.hyrrapp.modules.recommendation.dto.request.ActivityRecordRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchActivityRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchImpressionRequest;
import com.hyrrapp.modules.recommendation.dto.request.ImpressionRecordRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationActivityDto;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationSignalSummaryDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.service.RecommendationActivitySignalService;
import com.hyrrapp.modules.recommendation.service.RecommendationTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 07: Recommendation Tracking Controller Tests")
class RecommendationTrackingControllerTest {

    private MockMvc mockMvc;

    @Mock
    private RecommendationTrackingService trackingService;

    @Mock
    private RecommendationActivitySignalService signalService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("user101@example.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        HandlerMethodArgumentResolver principalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return testPrincipal;
            }
        };

        RecommendationTrackingController controller = new RecommendationTrackingController(
                trackingService,
                signalService
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(principalResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/tracking/impressions records a single impression")
    void testRecordSingleImpression() throws Exception {
        ImpressionRecordRequest request = ImpressionRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .position(0)
                .build();

        RecommendationImpression impression = RecommendationImpression.builder()
                .id(1L)
                .userId(101L)
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .position(0)
                .build();

        when(trackingService.recordImpression(any(UserPrincipal.class), any(ImpressionRecordRequest.class)))
                .thenReturn(impression);

        mockMvc.perform(post("/api/v1/recommendations/tracking/impressions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetId").value(501))
                .andExpect(jsonPath("$.data.category").value("JOBS"));

        verify(trackingService).recordImpression(eq(testPrincipal), any(ImpressionRecordRequest.class));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/tracking/impressions returns 400 when category is missing")
    void testRecordSingleImpression_Invalid() throws Exception {
        ImpressionRecordRequest invalid = ImpressionRecordRequest.builder()
                .targetId(501L)
                .build();

        mockMvc.perform(post("/api/v1/recommendations/tracking/impressions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());

        verify(trackingService, never()).recordImpression(any(), any());
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/tracking/impressions/batch records batch impressions")
    void testRecordBatchImpressions() throws Exception {
        ImpressionRecordRequest item = ImpressionRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .build();
        BatchImpressionRequest batch = BatchImpressionRequest.builder()
                .impressions(List.of(item))
                .batchId("b-1")
                .build();

        RecommendationImpression imp = RecommendationImpression.builder()
                .id(1L)
                .userId(101L)
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .build();

        when(trackingService.recordBatchImpressions(any(UserPrincipal.class), any(BatchImpressionRequest.class)))
                .thenReturn(List.of(imp));

        mockMvc.perform(post("/api/v1/recommendations/tracking/impressions/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(batch)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].targetId").value(501));

        verify(trackingService).recordBatchImpressions(eq(testPrincipal), any(BatchImpressionRequest.class));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/tracking/activities records single activity")
    void testRecordActivity() throws Exception {
        ActivityRecordRequest request = ActivityRecordRequest.builder()
                .activityType(RecommendationActivityType.JOB_RECOMMENDATION_CLICKED)
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .build();

        RecommendationActivityDto dto = RecommendationActivityDto.builder()
                .id(10L)
                .userId(101L)
                .activityType(RecommendationActivityType.JOB_RECOMMENDATION_CLICKED)
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .build();

        when(trackingService.recordActivity(any(UserPrincipal.class), any(ActivityRecordRequest.class)))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/recommendations/tracking/activities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activityType").value("JOB_RECOMMENDATION_CLICKED"));

        verify(trackingService).recordActivity(eq(testPrincipal), any(ActivityRecordRequest.class));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/tracking/activities/my returns user activity feed")
    void testGetUserActivities() throws Exception {
        RecommendationActivityDto dto = RecommendationActivityDto.builder()
                .id(1L)
                .activityType(RecommendationActivityType.JOB_VIEWED)
                .category(RecommendationCategory.JOBS)
                .targetId(500L)
                .build();

        PageResponse<RecommendationActivityDto> page = PageResponse.of(new PageImpl<>(List.of(dto), PageRequest.of(0, 20), 1));
        when(trackingService.getUserActivities(any(UserPrincipal.class), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/recommendations/tracking/activities/my")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].activityType").value("JOB_VIEWED"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/tracking/signals/summary returns signal summary profile")
    void testGetSignalSummary() throws Exception {
        RecommendationSignalSummaryDto summary = RecommendationSignalSummaryDto.builder()
                .userId(101L)
                .totalImpressions(200L)
                .totalActivities(50L)
                .build();

        when(signalService.getSignalSummary(any(UserPrincipal.class))).thenReturn(summary);

        mockMvc.perform(get("/api/v1/recommendations/tracking/signals/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalImpressions").value(200))
                .andExpect(jsonPath("$.data.totalActivities").value(50));
    }
}
