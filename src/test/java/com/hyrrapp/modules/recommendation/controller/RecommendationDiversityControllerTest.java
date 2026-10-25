package com.hyrrapp.modules.recommendation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.diversity.*;
import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankedResult;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.service.RecommendationDiversityFreshnessService;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationDiversityControllerTest {

    @Mock
    private RecommendationDiversityFreshnessService diversityFreshnessService;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @InjectMocks
    private RecommendationDiversityController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new org.springframework.web.method.support.HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(org.springframework.core.MethodParameter parameter) {
                        return parameter.getParameterType().equals(UserPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(org.springframework.core.MethodParameter parameter,
                                                  org.springframework.web.method.support.ModelAndViewContainer mavContainer,
                                                  org.springframework.web.context.request.NativeWebRequest webRequest,
                                                  org.springframework.web.bind.support.WebDataBinderFactory binderFactory) {
                        return testPrincipal;
                    }
                })
                .build();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/diversity/filter - Should filter and rank candidates")
    void testFilterAndRank() throws Exception {
        RankableItem<Object> item = RankableItem.builder()
                .id("job:101")
                .targetId(101L)
                .category(RecommendationCategory.JOBS)
                .rawScore(85.0)
                .build();

        DiversityFilterRequest request = DiversityFilterRequest.builder()
                .userId(1L)
                .companyId(10L)
                .category(RecommendationCategory.JOBS)
                .page(0)
                .size(10)
                .items(List.of(item))
                .build();

        DiversityFilterResponse<Object> mockResponse = DiversityFilterResponse.builder()
                .items(List.of(
                        RankedResult.builder()
                                .id("job:101")
                                .targetId(101L)
                                .rank(1)
                                .finalRankScore(92.5)
                                .build()
                ))
                .page(0)
                .size(10)
                .totalElements(1)
                .totalPages(1)
                .first(true)
                .last(true)
                .metrics(DeduplicationMetricsDto.builder()
                        .totalCandidatesReceived(1)
                        .finalEligibleCount(1)
                        .executionTimeMs(12L)
                        .build())
                .build();

        when(diversityFreshnessService.filterAndRank(anyList(), any(), any(), eq(0), eq(10)))
                .thenReturn(mockResponse);

        mockMvc.perform(post("/api/v1/recommendations/diversity/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].id").value("job:101"))
                .andExpect(jsonPath("$.data.items[0].finalRankScore").value(92.5))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/diversity/config - Should return effective config")
    void testGetDiversityConfig() throws Exception {
        DiversityConfigDto config = DiversityConfigDto.builder()
                .diversityEnabled(true)
                .maxPerCompany(2)
                .maxPerCategory(3)
                .freshnessDecayDays(30)
                .freshnessMaxBoost(15.0)
                .build();

        when(diversityFreshnessService.getDiversityConfig(eq(10L))).thenReturn(config);
        org.mockito.Mockito.doNothing().when(securityValidator).assertCompanyTenantAccess(testPrincipal, 10L);

        mockMvc.perform(get("/api/v1/recommendations/diversity/config")
                        .param("companyId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.maxPerCompany").value(2))
                .andExpect(jsonPath("$.data.maxPerCategory").value(3))
                .andExpect(jsonPath("$.data.freshnessDecayDays").value(30));
    }

    @Test
    @DisplayName("PUT /api/v1/recommendations/diversity/config - Should update config")
    void testUpdateDiversityConfig() throws Exception {
        DiversityConfigDto request = DiversityConfigDto.builder()
                .maxPerCompany(3)
                .maxPerCategory(4)
                .freshnessDecayDays(45)
                .build();

        DiversityConfigDto updated = DiversityConfigDto.builder()
                .maxPerCompany(3)
                .maxPerCategory(4)
                .freshnessDecayDays(45)
                .build();

        when(diversityFreshnessService.updateDiversityConfig(any(), eq(10L), any(DiversityConfigDto.class)))
                .thenReturn(updated);

        mockMvc.perform(put("/api/v1/recommendations/diversity/config")
                        .param("companyId", "10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.maxPerCompany").value(3))
                .andExpect(jsonPath("$.data.maxPerCategory").value(4));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/diversity/cache/clear - Should evict cache")
    void testClearDiversityCache() throws Exception {
        org.mockito.Mockito.doNothing().when(securityValidator).assertCompanyTenantAccess(testPrincipal, 10L);
        mockMvc.perform(post("/api/v1/recommendations/diversity/cache/clear")
                        .param("companyId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(diversityFreshnessService).invalidateDiversityCache(100L != 10L ? 10L : 100L);
    }
}
