package com.hyrrapp.modules.recommendation.explainability.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplanationFactorDto;
import com.hyrrapp.modules.recommendation.explainability.dto.MatchReasonDetailDto;
import com.hyrrapp.modules.recommendation.explainability.dto.MatchReasonRequest;
import com.hyrrapp.modules.recommendation.explainability.dto.RecommendationExplanationDto;
import com.hyrrapp.modules.recommendation.explainability.model.ExplanationFactorCategory;
import com.hyrrapp.modules.recommendation.explainability.model.FactorStatus;
import com.hyrrapp.modules.recommendation.explainability.service.RecommendationExplainabilityService;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationExplainabilityControllerTest {

    @Mock
    private RecommendationExplainabilityService explainabilityService;

    @InjectMocks
    private RecommendationExplainabilityController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("user@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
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
                        return testPrincipal;
                    }
                })
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/explain - Should return evidence-based explanation")
    void testGetExplanation() throws Exception {
        RecommendationExplanationDto explanation = RecommendationExplanationDto.builder()
                .recommendationId("job:101")
                .targetId(101L)
                .category(RecommendationCategory.JOBS)
                .score(88.0)
                .scoreSemantics(ScoreSemantics.JOB_RELEVANCE_SCORE)
                .headline("Matches 3 required skills")
                .summary("Role aligns with Java backend experience.")
                .confidenceLevel("HIGH")
                .factors(List.of(
                        ExplanationFactorDto.builder()
                                .category(ExplanationFactorCategory.SKILL_ALIGNMENT)
                                .factorName("Skills Alignment")
                                .status(FactorStatus.MATCHED)
                                .evidenceDescription("Matches Java and Spring Boot.")
                                .build()
                ))
                .build();

        when(explainabilityService.explainRecommendation(any(), eq(RecommendationCategory.JOBS), eq(101L), any()))
                .thenReturn(explanation);

        mockMvc.perform(get("/api/v1/recommendations/explain")
                        .param("category", "JOBS")
                        .param("targetId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.recommendationId").value("job:101"))
                .andExpect(jsonPath("$.data.headline").value("Matches 3 required skills"))
                .andExpect(jsonPath("$.data.factors[0].status").value("MATCHED"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/explain/evaluate - Should evaluate explanation with contextual signals")
    void testEvaluateExplanation() throws Exception {
        MatchReasonRequest request = MatchReasonRequest.builder()
                .targetId(202L)
                .category(RecommendationCategory.COMPANIES)
                .build();

        RecommendationExplanationDto explanation = RecommendationExplanationDto.builder()
                .recommendationId("comp:202")
                .targetId(202L)
                .category(RecommendationCategory.COMPANIES)
                .headline("Company in your field")
                .build();

        when(explainabilityService.explainRecommendation(any(), eq(RecommendationCategory.COMPANIES), eq(202L), any()))
                .thenReturn(explanation);

        mockMvc.perform(post("/api/v1/recommendations/explain/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.headline").value("Company in your field"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/explain/candidate-match - Should return candidate match reasons")
    void testGetCandidateJobMatchReason() throws Exception {
        MatchReasonRequest request = MatchReasonRequest.builder()
                .jobId(303L)
                .candidateId(404L)
                .category(RecommendationCategory.CANDIDATES)
                .targetId(404L)
                .build();

        MatchReasonDetailDto detail = MatchReasonDetailDto.builder()
                .jobId(303L)
                .jobTitle("Lead Architect")
                .candidateId(404L)
                .candidateName("John Doe")
                .overallCompatibilityScore(91.0)
                .compatibilityLevel("EXCELLENT_MATCH")
                .actionableRecommendation("Proceed to screening.")
                .build();

        when(explainabilityService.explainCandidateJobMatch(any(), eq(303L), eq(404L)))
                .thenReturn(detail);

        mockMvc.perform(post("/api/v1/recommendations/explain/candidate-match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobTitle").value("Lead Architect"))
                .andExpect(jsonPath("$.data.candidateName").value("John Doe"))
                .andExpect(jsonPath("$.data.overallCompatibilityScore").value(91.0));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/explain/factors - Should return supported factor categories")
    void testGetSupportedFactors() throws Exception {
        when(explainabilityService.getSupportedFactorCategories())
                .thenReturn(List.of(ExplanationFactorCategory.SKILL_ALIGNMENT, ExplanationFactorCategory.WORKFLOW_URGENCY));

        mockMvc.perform(get("/api/v1/recommendations/explain/factors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0]").value("SKILL_ALIGNMENT"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/explain/cache/clear - Should evict cache")
    void testClearExplanationCache() throws Exception {
        mockMvc.perform(post("/api/v1/recommendations/explain/cache/clear")
                        .param("targetId", "101")
                        .param("category", "JOBS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(explainabilityService).invalidateExplanationCache(101L, RecommendationCategory.JOBS);
    }
}
