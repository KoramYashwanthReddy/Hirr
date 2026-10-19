package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.RecommendationFeedbackController;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationDismissalStatusDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 10: Recommendation Feedback Controller Tests")
class RecommendationFeedbackControllerTest {

    private MockMvc mockMvc;

    @Mock
    private RecommendationFeedbackService feedbackService;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("candidate@hyrrapp.com")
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

        RecommendationFeedbackController controller = new RecommendationFeedbackController(feedbackService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(principalResolver, new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/feedback - Should submit feedback successfully")
    void shouldSubmitFeedback() throws Exception {
        RecommendationFeedback feedback = RecommendationFeedback.builder()
                .id(1L)
                .userId(42L)
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .feedbackType(FeedbackType.NOT_RELEVANT)
                .active(true)
                .reason("Different domain")
                .build();

        when(feedbackService.submitFeedback(any(), any())).thenReturn(feedback);

        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .feedbackType(FeedbackType.NOT_RELEVANT)
                .reason("Different domain")
                .build();

        mockMvc.perform(post("/api/v1/recommendations/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetId").value(101))
                .andExpect(jsonPath("$.data.feedbackType").value("NOT_RELEVANT"))
                .andExpect(jsonPath("$.data.active").value(true));

        verify(feedbackService).submitFeedback(eq(testPrincipal), any());
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/feedback/dismiss - Should dismiss recommendation")
    void shouldDismissRecommendation() throws Exception {
        RecommendationFeedback feedback = RecommendationFeedback.builder()
                .id(2L)
                .userId(42L)
                .category(RecommendationCategory.JOBS)
                .targetId(102L)
                .feedbackType(FeedbackType.DISMISS)
                .active(true)
                .dismissedAt(LocalDateTime.now())
                .build();

        when(feedbackService.dismissRecommendation(any(), any())).thenReturn(feedback);

        RecommendationDismissalRequest request = RecommendationDismissalRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(102L)
                .feedbackType(FeedbackType.DISMISS)
                .durationDays(30)
                .build();

        mockMvc.perform(post("/api/v1/recommendations/feedback/dismiss")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetId").value(102))
                .andExpect(jsonPath("$.data.active").value(true));

        verify(feedbackService).dismissRecommendation(eq(testPrincipal), any());
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/feedback/restore - Should restore dismissal")
    void shouldRestoreDismissal() throws Exception {
        RecommendationFeedback restored = RecommendationFeedback.builder()
                .id(3L)
                .userId(42L)
                .category(RecommendationCategory.JOBS)
                .targetId(103L)
                .feedbackType(FeedbackType.DISMISS)
                .active(false)
                .build();

        when(feedbackService.restoreDismissal(eq(testPrincipal), eq(RecommendationCategory.JOBS), eq(103L)))
                .thenReturn(restored);

        mockMvc.perform(post("/api/v1/recommendations/feedback/restore")
                        .param("category", "JOBS")
                        .param("targetId", "103"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetId").value(103))
                .andExpect(jsonPath("$.data.active").value(false));

        verify(feedbackService).restoreDismissal(eq(testPrincipal), eq(RecommendationCategory.JOBS), eq(103L));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/feedback/status/{category}/{targetId} - Should get status")
    void shouldGetDismissalStatus() throws Exception {
        RecommendationDismissalStatusDto statusDto = RecommendationDismissalStatusDto.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(104L)
                .suppressed(true)
                .active(true)
                .feedbackType(FeedbackType.WRONG_SKILLS)
                .reason("Requires Rust")
                .expired(false)
                .build();

        when(feedbackService.getDismissalStatus(eq(testPrincipal), eq(RecommendationCategory.JOBS), eq(104L)))
                .thenReturn(statusDto);

        mockMvc.perform(get("/api/v1/recommendations/feedback/status/JOBS/104"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetId").value(104))
                .andExpect(jsonPath("$.data.suppressed").value(true))
                .andExpect(jsonPath("$.data.feedbackType").value("WRONG_SKILLS"));

        verify(feedbackService).getDismissalStatus(eq(testPrincipal), eq(RecommendationCategory.JOBS), eq(104L));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/feedback/suppressed - Should get suppressed targets")
    void shouldGetSuppressedTargets() throws Exception {
        when(feedbackService.getSuppressedTargetIds(eq(42L), eq(RecommendationCategory.JOBS)))
                .thenReturn(Set.of(101L, 102L, 103L));

        mockMvc.perform(get("/api/v1/recommendations/feedback/suppressed")
                        .param("category", "JOBS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());

        verify(feedbackService).getSuppressedTargetIds(eq(42L), eq(RecommendationCategory.JOBS));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/feedback - Should get feedback history")
    void shouldGetFeedbackHistory() throws Exception {
        when(feedbackService.getUserFeedbackHistory(eq(testPrincipal), eq(RecommendationCategory.JOBS), eq(true), any()))
                .thenReturn(new PageImpl<>(List.of(
                        RecommendationFeedback.builder().id(1L).userId(42L).build()
                )));

        mockMvc.perform(get("/api/v1/recommendations/feedback")
                        .param("category", "JOBS")
                        .param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());

        verify(feedbackService).getUserFeedbackHistory(eq(testPrincipal), eq(RecommendationCategory.JOBS), eq(true), any());
    }

    @Test
    @DisplayName("DELETE /api/v1/recommendations/feedback/{category}/{targetId} - Should remove feedback")
    void shouldRemoveFeedback() throws Exception {
        doNothing().when(feedbackService).removeFeedback(eq(testPrincipal), eq(RecommendationCategory.JOBS), eq(105L));

        mockMvc.perform(delete("/api/v1/recommendations/feedback/JOBS/105"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(feedbackService).removeFeedback(eq(testPrincipal), eq(RecommendationCategory.JOBS), eq(105L));
    }
}
