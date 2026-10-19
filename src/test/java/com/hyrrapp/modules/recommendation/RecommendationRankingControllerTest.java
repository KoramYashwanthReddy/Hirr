package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.RecommendationRankingController;
import com.hyrrapp.modules.recommendation.dto.ranking.*;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RankingStrategyType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import com.hyrrapp.modules.recommendation.service.UnifiedRecommendationRankingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 21: Unified Recommendation Ranking Controller Tests")
class RecommendationRankingControllerTest {

    private MockMvc mockMvc;

    @Mock
    private UnifiedRecommendationRankingService rankingService;

    @Mock
    private com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator securityValidator;

    private UserPrincipal adminPrincipal;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        RecommendationRankingController controller = new RecommendationRankingController(rankingService, securityValidator);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(
                        new PageableHandlerMethodArgumentResolver(),
                        new HandlerMethodArgumentResolver() {
                            @Override
                            public boolean supportsParameter(MethodParameter parameter) {
                                return parameter.getParameterType().equals(UserPrincipal.class);
                            }

                            @Override
                            public Object resolveArgument(MethodParameter parameter,
                                                          ModelAndViewContainer mavContainer,
                                                          NativeWebRequest webRequest,
                                                          WebDataBinderFactory binderFactory) {
                                return adminPrincipal;
                            }
                        }
                )
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/ranking/evaluate - Should evaluate and return ranked page")
    void testEvaluateAndRank_Success() throws Exception {
        RankableItem<Object> item = RankableItem.builder()
                .id("job:101")
                .targetId(101L)
                .category(RecommendationCategory.JOBS)
                .scoreSemantics(ScoreSemantics.JOB_RELEVANCE_SCORE)
                .rawScore(85.0)
                .build();

        RankingEvaluationRequest request = RankingEvaluationRequest.builder()
                .rankingFamily(RankingFamily.OPPORTUNITY_MATCHING)
                .items(List.of(item))
                .page(0)
                .size(10)
                .build();

        RankedResult<Object> rankedResult = RankedResult.builder()
                .id("job:101")
                .targetId(101L)
                .rank(1)
                .category(RecommendationCategory.JOBS)
                .rankingFamily(RankingFamily.OPPORTUNITY_MATCHING)
                .scoreSemantics(ScoreSemantics.JOB_RELEVANCE_SCORE)
                .rawScore(85.0)
                .normalizedScore(85.0)
                .finalRankScore(95.0)
                .rankingExplanation("Ranked #1 with 95% relevance")
                .scoreBreakdown(Map.of("base_score", 85.0, "final_calibrated_score", 95.0))
                .build();

        PageResponse<RankedResult<Object>> pageResponse = PageResponse.of(
                new PageImpl<>(List.of(rankedResult), PageRequest.of(0, 10), 1)
        );

        when(rankingService.rank(any(), any(), eq(0), eq(10))).thenReturn(pageResponse);

        mockMvc.perform(post("/api/v1/recommendations/ranking/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value("job:101"))
                .andExpect(jsonPath("$.data.content[0].rank").value(1))
                .andExpect(jsonPath("$.data.content[0].finalRankScore").value(95.0))
                .andExpect(jsonPath("$.data.content[0].rankingExplanation").value("Ranked #1 with 95% relevance"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/ranking/config - Should return effective ranking config")
    void testGetRankingConfig_Success() throws Exception {
        RankingConfigDto config = RankingConfigDto.builder()
                .rankingEnabled(true)
                .defaultStrategy("UNIFIED_HYBRID")
                .freshnessWeight(0.15)
                .preferenceWeight(0.20)
                .minScoreThreshold(50.0)
                .candidatePoolLimit(200)
                .cacheTtlMinutes(60)
                .version("v21.1.0")
                .build();

        when(rankingService.getRankingConfig(any())).thenReturn(config);

        mockMvc.perform(get("/api/v1/recommendations/ranking/config")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.rankingEnabled").value(true))
                .andExpect(jsonPath("$.data.defaultStrategy").value("UNIFIED_HYBRID"))
                .andExpect(jsonPath("$.data.freshnessWeight").value(0.15))
                .andExpect(jsonPath("$.data.version").value("v21.1.0"));
    }

    @Test
    @DisplayName("PUT /api/v1/recommendations/ranking/config - Should update config successfully")
    void testUpdateRankingConfig_Success() throws Exception {
        RankingConfigDto updateReq = RankingConfigDto.builder()
                .rankingEnabled(true)
                .defaultStrategy("TALENT_ACQUISITION_STRATEGY")
                .freshnessWeight(0.20)
                .preferenceWeight(0.25)
                .minScoreThreshold(60.0)
                .candidatePoolLimit(150)
                .build();

        RankingConfigDto updated = RankingConfigDto.builder()
                .rankingEnabled(true)
                .defaultStrategy("TALENT_ACQUISITION_STRATEGY")
                .freshnessWeight(0.20)
                .preferenceWeight(0.25)
                .minScoreThreshold(60.0)
                .candidatePoolLimit(150)
                .version("v21.1.0")
                .build();

        when(rankingService.updateRankingConfig(any(), any(), any())).thenReturn(updated);

        mockMvc.perform(put("/api/v1/recommendations/ranking/config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.defaultStrategy").value("TALENT_ACQUISITION_STRATEGY"))
                .andExpect(jsonPath("$.data.freshnessWeight").value(0.20));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/ranking/strategies - Should list available strategies")
    void testGetAvailableStrategies_Success() throws Exception {
        RankingStrategyInfoDto strategyInfo = RankingStrategyInfoDto.builder()
                .strategyType(RankingStrategyType.OPPORTUNITY_MATCHING_STRATEGY)
                .name("Opportunity Matching Strategy")
                .description("Ranks jobs using skill alignment and freshness")
                .supportedFamilies(List.of(RankingFamily.OPPORTUNITY_MATCHING))
                .active(true)
                .build();

        when(rankingService.getAvailableStrategies()).thenReturn(List.of(strategyInfo));

        mockMvc.perform(get("/api/v1/recommendations/ranking/strategies")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].strategyType").value("OPPORTUNITY_MATCHING_STRATEGY"))
                .andExpect(jsonPath("$.data[0].name").value("Opportunity Matching Strategy"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/ranking/cache/clear - Should evict cache")
    void testClearRankingCache_Success() throws Exception {
        mockMvc.perform(post("/api/v1/recommendations/ranking/cache/clear")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(rankingService).invalidateRankingCache(any());
    }
}
