package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.RecommendationPreferenceController;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 06: Recommendation Preference Controller Tests")
class RecommendationPreferenceControllerTest {

    private MockMvc mockMvc;

    @Mock
    private RecommendationPreferenceService preferenceService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(101L)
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

        RecommendationPreferenceController controller = new RecommendationPreferenceController(preferenceService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(principalResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/preferences returns current user preferences")
    void testGetPreferences() throws Exception {
        RecommendationPreferencesDto dto = RecommendationPreferencesDto.builder()
                .discoveryPace("BALANCED")
                .minMatchScoreThreshold(70)
                .enabledCategories(List.of("JOBS", "SKILLS"))
                .build();

        when(preferenceService.getPreferences(any(UserPrincipal.class))).thenReturn(dto);

        mockMvc.perform(get("/api/v1/recommendations/preferences")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.discoveryPace").value("BALANCED"))
                .andExpect(jsonPath("$.data.minMatchScoreThreshold").value(70))
                .andExpect(jsonPath("$.data.enabledCategories[0]").value("JOBS"));

        verify(preferenceService).getPreferences(testPrincipal);
    }

    @Test
    @DisplayName("PUT /api/v1/recommendations/preferences updates preferences with valid payload")
    void testUpdatePreferences_Valid() throws Exception {
        RecommendationPreferencesDto request = RecommendationPreferencesDto.builder()
                .discoveryPace("STRICT")
                .minMatchScoreThreshold(80)
                .preferredLocations(List.of("Austin, TX"))
                .build();

        when(preferenceService.updatePreferences(any(UserPrincipal.class), any(RecommendationPreferencesDto.class)))
                .thenReturn(request);

        mockMvc.perform(put("/api/v1/recommendations/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.discoveryPace").value("STRICT"))
                .andExpect(jsonPath("$.data.minMatchScoreThreshold").value(80));

        verify(preferenceService).updatePreferences(eq(testPrincipal), any(RecommendationPreferencesDto.class));
    }

    @Test
    @DisplayName("PUT /api/v1/recommendations/preferences returns 400 when validation fails")
    void testUpdatePreferences_Invalid() throws Exception {
        RecommendationPreferencesDto invalidRequest = RecommendationPreferencesDto.builder()
                .discoveryPace("INVALID_PACE")
                .minMatchScoreThreshold(40) // Below 50
                .build();

        mockMvc.perform(put("/api/v1/recommendations/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        verify(preferenceService, never()).updatePreferences(any(), any());
    }

    @Test
    @DisplayName("PATCH /api/v1/recommendations/preferences selectively updates preferences")
    void testPatchPreferences() throws Exception {
        RecommendationPreferencesDto patchRequest = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(85)
                .build();

        RecommendationPreferencesDto updatedResponse = RecommendationPreferencesDto.builder()
                .discoveryPace("BALANCED")
                .minMatchScoreThreshold(85)
                .build();

        when(preferenceService.patchPreferences(any(UserPrincipal.class), any(RecommendationPreferencesDto.class)))
                .thenReturn(updatedResponse);

        mockMvc.perform(patch("/api/v1/recommendations/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(patchRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.minMatchScoreThreshold").value(85));

        verify(preferenceService).patchPreferences(eq(testPrincipal), any(RecommendationPreferencesDto.class));
    }

    @Test
    @DisplayName("DELETE /api/v1/recommendations/preferences resets preferences to defaults")
    void testResetPreferences() throws Exception {
        doNothing().when(preferenceService).resetPreferences(any(UserPrincipal.class));

        mockMvc.perform(delete("/api/v1/recommendations/preferences")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(preferenceService).resetPreferences(testPrincipal);
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/preferences/options returns supported options")
    void testGetOptions() throws Exception {
        when(preferenceService.getSupportedCategories()).thenReturn(List.of("JOBS", "COMPANIES", "PEOPLE", "SKILLS", "CAREER_GROWTH", "SIMILAR_JOBS"));
        when(preferenceService.getDefaultPreferences()).thenReturn(RecommendationPreferencesDto.builder().discoveryPace("BALANCED").build());

        mockMvc.perform(get("/api/v1/recommendations/preferences/options")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.supportedCategories[0]").value("JOBS"))
                .andExpect(jsonPath("$.data.defaultThreshold").value(70))
                .andExpect(jsonPath("$.data.minThreshold").value(50))
                .andExpect(jsonPath("$.data.maxThreshold").value(95));
    }
}
