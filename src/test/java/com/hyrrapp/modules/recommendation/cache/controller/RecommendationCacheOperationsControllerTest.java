package com.hyrrapp.modules.recommendation.cache.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.cache.dto.RecommendationCacheMetricsDto;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionRequest;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionResult;
import com.hyrrapp.modules.recommendation.cache.service.RecommendationCacheKeyBuilder;
import com.hyrrapp.modules.recommendation.cache.service.RecommendationCacheService;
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
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationCacheOperationsControllerTest {

    @Mock
    private RecommendationCacheService cacheService;

    @Mock
    private RecommendationCacheKeyBuilder keyBuilder;

    @InjectMocks
    private RecommendationCacheOperationsController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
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
                        return adminPrincipal;
                    }
                })
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/cache/metrics returns operational metrics")
    void testGetCacheMetrics() throws Exception {
        RecommendationCacheMetricsDto metrics = RecommendationCacheMetricsDto.builder()
                .totalRequests(100)
                .totalHits(85)
                .totalMisses(15)
                .hitRatioPercent(85.0)
                .totalWrites(20)
                .totalEvictions(5)
                .totalRedisErrors(0)
                .averageReadLatencyMs(1.5)
                .averageWriteLatencyMs(2.0)
                .categoryHits(Map.of("JOBS", 50L, "COMPANIES", 35L))
                .categoryMisses(Map.of("JOBS", 10L, "COMPANIES", 5L))
                .recordedAt(LocalDateTime.now())
                .build();

        when(cacheService.getMetrics()).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/recommendations/cache/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalRequests").value(100))
                .andExpect(jsonPath("$.data.totalHits").value(85))
                .andExpect(jsonPath("$.data.hitRatioPercent").value(85.0));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/cache/metrics/reset clears counters")
    void testResetCacheMetrics() throws Exception {
        mockMvc.perform(post("/api/v1/recommendations/cache/metrics/reset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("OK"));

        verify(cacheService).resetMetrics();
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/cache/clear executes targeted eviction")
    void testClearTargetedCache() throws Exception {
        TargetedCacheEvictionRequest request = TargetedCacheEvictionRequest.builder()
                .category("JOBS")
                .userId(42L)
                .reason("Manual test clear")
                .build();

        TargetedCacheEvictionResult result = TargetedCacheEvictionResult.builder()
                .status("PROCESSED")
                .category("JOBS")
                .userId(42L)
                .evictedPatterns(List.of("hirr:rec:jobs:42:*"))
                .executionTimeMs(2)
                .timestamp(LocalDateTime.now())
                .message("Targeted recommendation cache eviction successfully executed")
                .build();

        when(cacheService.evictTargeted(any(TargetedCacheEvictionRequest.class))).thenReturn(result);

        mockMvc.perform(post("/api/v1/recommendations/cache/clear")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                .andExpect(jsonPath("$.data.category").value("JOBS"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/cache/validate-key verifies valid key structure")
    void testValidateKey() throws Exception {
        when(keyBuilder.validateKey("hirr:rec:jobs:u:10:p0:s10:default")).thenReturn(true);

        mockMvc.perform(get("/api/v1/recommendations/cache/validate-key")
                        .param("key", "hirr:rec:jobs:u:10:p0:s10:default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.valid").value(true));
    }
}
