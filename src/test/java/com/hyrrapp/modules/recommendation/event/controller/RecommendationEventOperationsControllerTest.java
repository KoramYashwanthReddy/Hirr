package com.hyrrapp.modules.recommendation.event.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventMetricsDto;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventProcessingResult;
import com.hyrrapp.modules.recommendation.event.dto.TriggerRecommendationRefreshRequest;
import com.hyrrapp.modules.recommendation.event.service.RecommendationEventUpdateService;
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

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationEventOperationsControllerTest {

    @Mock
    private RecommendationEventUpdateService eventUpdateService;

    @InjectMocks
    private RecommendationEventOperationsController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal userPrincipal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        userPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("user@example.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().equals(UserPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return userPrincipal;
                    }
                })
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/events/refresh - Regular user triggers refresh for themselves")
    void testTriggerRefresh_userEnforcesOwnership() throws Exception {
        TriggerRecommendationRefreshRequest request = TriggerRecommendationRefreshRequest.builder()
                .userId(999L) // Attempts to specify another user ID
                .forceRebuildProfile(true)
                .build();

        RecommendationEventProcessingResult mockResult = RecommendationEventProcessingResult.builder()
                .eventId("manual-refresh-1")
                .eventType(EventType.RECOMMENDATION_REFRESH_REQUESTED)
                .status("PROCESSED")
                .userId(42L) // Forced to own ID
                .affectedCategories(List.of(RecommendationCategory.JOBS, RecommendationCategory.SKILLS))
                .build();

        when(eventUpdateService.triggerManualRefresh(any())).thenReturn(mockResult);

        mockMvc.perform(post("/api/v1/recommendations/events/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                .andExpect(jsonPath("$.data.userId").value(42));

        verify(eventUpdateService).triggerManualRefresh(any());
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/events/metrics - Returns live operational metrics")
    void testGetMetrics() throws Exception {
        RecommendationEventMetricsDto metrics = RecommendationEventMetricsDto.builder()
                .totalEventsReceived(150)
                .totalEventsProcessed(145)
                .totalDuplicatesIgnored(4)
                .totalEventsFailed(1)
                .averageProcessingTimeMs(8.45)
                .eventTypeCounts(Map.of("JOB_POSTING_CLOSED", 40L, "APPLICATION_SUBMITTED", 105L))
                .build();

        when(eventUpdateService.getMetrics()).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/recommendations/events/metrics")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEventsReceived").value(150))
                .andExpect(jsonPath("$.data.totalEventsProcessed").value(145))
                .andExpect(jsonPath("$.data.totalDuplicatesIgnored").value(4))
                .andExpect(jsonPath("$.data.averageProcessingTimeMs").value(8.45));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/events/simulate - Admin simulates domain event")
    void testSimulateEvent() throws Exception {
        RecommendationEventProcessingResult simResult = RecommendationEventProcessingResult.builder()
                .eventId("sim-100")
                .eventType(EventType.JOB_POSTING_CLOSED)
                .status("PROCESSED")
                .aggregateId(55L)
                .companyId(10L)
                .affectedCategories(List.of(RecommendationCategory.JOBS, RecommendationCategory.CANDIDATES))
                .build();

        when(eventUpdateService.processDomainEvent(any())).thenReturn(simResult);

        mockMvc.perform(post("/api/v1/recommendations/events/simulate")
                        .param("eventType", "JOB_POSTING_CLOSED")
                        .param("jobId", "55")
                        .param("companyId", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eventType").value("JOB_POSTING_CLOSED"))
                .andExpect(jsonPath("$.data.aggregateId").value(55))
                .andExpect(jsonPath("$.data.status").value("PROCESSED"));
    }
}
