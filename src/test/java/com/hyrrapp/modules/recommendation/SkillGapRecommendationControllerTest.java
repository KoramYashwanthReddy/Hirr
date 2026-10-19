package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.SkillGapRecommendationController;
import com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.UserLearningObjectiveDto;
import com.hyrrapp.modules.recommendation.dto.request.UserLearningObjectiveRequest;
import com.hyrrapp.modules.recommendation.dto.response.LearningProgressSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillGapAnalysisResponseDto;
import com.hyrrapp.modules.recommendation.enums.LearningObjectiveStatus;
import com.hyrrapp.modules.recommendation.enums.SkillGapStatus;
import com.hyrrapp.modules.recommendation.enums.SkillPriority;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.SkillGapRecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 15: Skill Gap Recommendation Controller Tests")
class SkillGapRecommendationControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private SkillGapRecommendationService skillGapService;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @InjectMocks
    private SkillGapRecommendationController controller;

    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("engineer@hyrrapp.com")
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

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(principalResolver)
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/skills/gap - Should return analysis payload")
    void shouldReturnSkillGapAnalysis() throws Exception {
        SkillGapAnalysisResponseDto response = SkillGapAnalysisResponseDto.builder()
                .targetRole("Java Developer")
                .readinessScore(74.5)
                .readinessLevel("MODERATELY_PREPARED")
                .matchedSkillsCount(3)
                .missingSkillsCount(2)
                .totalMatchingJobsAnalyzed(8)
                .build();

        when(skillGapService.analyzeSkillGap(eq(testPrincipal), eq("Java Developer")))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/recommendations/skills/gap")
                        .param("targetRole", "Java Developer")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetRole").value("Java Developer"))
                .andExpect(jsonPath("$.data.readinessScore").value(74.5))
                .andExpect(jsonPath("$.data.readinessLevel").value("MODERATELY_PREPARED"));

        verify(securityValidator).assertUserNotAdmin(testPrincipal);
        verify(skillGapService).analyzeSkillGap(eq(testPrincipal), eq("Java Developer"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/skills/recommendations - Should return prioritized list")
    void shouldReturnPrioritizedSkillRecommendations() throws Exception {
        SkillGapRecommendationDto dto = SkillGapRecommendationDto.builder()
                .skillName("Docker")
                .skillCategory("Cloud & DevOps")
                .marketDemandScore(85)
                .priority(SkillPriority.CRITICAL)
                .gapStatus(SkillGapStatus.MISSING_SKILL)
                .build();

        when(skillGapService.getPrioritizedSkillRecommendations(eq(testPrincipal), eq("DevOps"), eq(5)))
                .thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/recommendations/skills/recommendations")
                        .param("targetRole", "DevOps")
                        .param("limit", "5")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].skillName").value("Docker"))
                .andExpect(jsonPath("$.data[0].marketDemandScore").value(85));

        verify(skillGapService).getPrioritizedSkillRecommendations(eq(testPrincipal), eq("DevOps"), eq(5));
    }

    @Test
    @DisplayName("Learning Objectives CRUD endpoints - POST, GET, PUT, DELETE work properly")
    void shouldHandleLearningObjectivesCrud() throws Exception {
        UserLearningObjectiveDto dto = UserLearningObjectiveDto.builder()
                .id(100L)
                .userId(42L)
                .skillName("Spring Boot")
                .targetRole("Backend Engineer")
                .status(LearningObjectiveStatus.PLANNED)
                .priority(SkillPriority.HIGH)
                .build();

        // 1. GET
        when(skillGapService.getUserLearningObjectives(eq(testPrincipal))).thenReturn(List.of(dto));
        mockMvc.perform(get("/api/v1/recommendations/skills/objectives"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].skillName").value("Spring Boot"));

        // 2. POST
        UserLearningObjectiveRequest createReq = UserLearningObjectiveRequest.builder()
                .skillName("Spring Boot")
                .targetRole("Backend Engineer")
                .priority(SkillPriority.HIGH)
                .build();

        when(skillGapService.createLearningObjective(eq(testPrincipal), any(UserLearningObjectiveRequest.class)))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/recommendations/skills/objectives")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(100));

        // 3. PUT
        dto.setStatus(LearningObjectiveStatus.COMPLETED);
        UserLearningObjectiveRequest updateReq = UserLearningObjectiveRequest.builder()
                .status(LearningObjectiveStatus.COMPLETED)
                .build();

        when(skillGapService.updateLearningObjective(eq(testPrincipal), eq(100L), any(UserLearningObjectiveRequest.class)))
                .thenReturn(dto);

        mockMvc.perform(put("/api/v1/recommendations/skills/objectives/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // 4. DELETE
        mockMvc.perform(delete("/api/v1/recommendations/skills/objectives/100"))
                .andExpect(status().isOk());

        verify(skillGapService).deleteLearningObjective(eq(testPrincipal), eq(100L));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/skills/progress - Should return learning progress metrics")
    void shouldReturnLearningProgress() throws Exception {
        LearningProgressSummaryDto summary = LearningProgressSummaryDto.builder()
                .totalObjectives(5)
                .plannedCount(2)
                .inProgressCount(1)
                .completedCount(2)
                .dismissedCount(0)
                .completionRate(40.0)
                .build();

        when(skillGapService.getLearningProgressSummary(eq(testPrincipal))).thenReturn(summary);

        mockMvc.perform(get("/api/v1/recommendations/skills/progress"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalObjectives").value(5))
                .andExpect(jsonPath("$.data.completionRate").value(40.0));

        verify(skillGapService).getLearningProgressSummary(eq(testPrincipal));
    }
}
