package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.UserInterestProfileController;
import com.hyrrapp.modules.recommendation.dto.DimensionScoreDto;
import com.hyrrapp.modules.recommendation.dto.response.BehavioralIntentSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.ProfileRebuildResponseDto;
import com.hyrrapp.modules.recommendation.dto.response.UserInterestProfileDto;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.InterestDimension;
import com.hyrrapp.modules.recommendation.service.UserInterestProfilingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 08: User Interest Profile Controller Tests")
class UserInterestProfileControllerTest {

    private MockMvc mockMvc;

    @Mock
    private UserInterestProfilingService profilingService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UserPrincipal activeUser;
    private UserPrincipal currentPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper.registerModule(new JavaTimeModule());

        activeUser = UserPrincipal.builder()
                .id(100L)
                .email("user@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        currentPrincipal = activeUser;

        HandlerMethodArgumentResolver authenticationPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return currentPrincipal;
            }
        };

        UserInterestProfileController controller = new UserInterestProfileController(profilingService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(authenticationPrincipalResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/profile/me - Should return 200 OK with effective profile")
    void getMyProfile_Success() throws Exception {
        UserInterestProfileDto profile = UserInterestProfileDto.builder()
                .userId(100L)
                .primaryIntent(BehavioralIntent.ACTIVELY_JOB_SEEKING)
                .secondaryIntent(BehavioralIntent.SKILL_DEVELOPMENT)
                .intentConfidence(88)
                .intentExplanation("Active job search detected")
                .topSkills(List.of(
                        DimensionScoreDto.builder().dimension(InterestDimension.SKILL).key("Java").score(90).build(),
                        DimensionScoreDto.builder().dimension(InterestDimension.SKILL).key("Spring Boot").score(85).build()
                ))
                .profileVersion(1L)
                .lastCalculatedAt(LocalDateTime.now())
                .build();

        when(profilingService.getEffectiveProfile(any(UserPrincipal.class))).thenReturn(profile);

        mockMvc.perform(get("/api/v1/recommendations/profile/me")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(100))
                .andExpect(jsonPath("$.data.primaryIntent").value("ACTIVELY_JOB_SEEKING"))
                .andExpect(jsonPath("$.data.secondaryIntent").value("SKILL_DEVELOPMENT"))
                .andExpect(jsonPath("$.data.intentConfidence").value(88))
                .andExpect(jsonPath("$.data.topSkills[0].key").value("Java"))
                .andExpect(jsonPath("$.data.topSkills[0].score").value(90));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/profile/intent - Should return 200 OK with intent summary")
    void getMyBehavioralIntent_Success() throws Exception {
        BehavioralIntentSummaryDto intent = BehavioralIntentSummaryDto.builder()
                .userId(100L)
                .primaryIntent(BehavioralIntent.EXPLORING_OPPORTUNITIES)
                .confidence(65)
                .explanation("Broad career exploration")
                .keySignals(List.of("Target titles: Software Engineer", "Key skills: Java, Python"))
                .calculatedAt(LocalDateTime.now())
                .build();

        when(profilingService.getBehavioralIntent(any(UserPrincipal.class))).thenReturn(intent);

        mockMvc.perform(get("/api/v1/recommendations/profile/intent")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(100))
                .andExpect(jsonPath("$.data.primaryIntent").value("EXPLORING_OPPORTUNITIES"))
                .andExpect(jsonPath("$.data.confidence").value(65))
                .andExpect(jsonPath("$.data.keySignals[0]").value("Target titles: Software Engineer"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/profile/refresh - Should return 200 OK with rebuilt status")
    void refreshProfile_Success() throws Exception {
        ProfileRebuildResponseDto response = ProfileRebuildResponseDto.builder()
                .userId(100L)
                .status("REBUILT_SUCCESSFULLY")
                .primaryIntent(BehavioralIntent.ACTIVELY_JOB_SEEKING)
                .dimensionsComputed(14)
                .rebuiltAt(LocalDateTime.now())
                .build();

        when(profilingService.rebuildProfile(any(UserPrincipal.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/recommendations/profile/refresh")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("REBUILT_SUCCESSFULLY"))
                .andExpect(jsonPath("$.data.primaryIntent").value("ACTIVELY_JOB_SEEKING"))
                .andExpect(jsonPath("$.data.dimensionsComputed").value(14));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/profile/me - Should return 403 Forbidden for admin accounts")
    void getMyProfile_AdminForbidden() throws Exception {
        when(profilingService.getEffectiveProfile(any(UserPrincipal.class)))
                .thenThrow(new AccessDeniedException("Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded from recommendation interaction feeds"));

        mockMvc.perform(get("/api/v1/recommendations/profile/me")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }
}
