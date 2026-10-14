package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.service.ProfileService;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class UserProfileFollowIntegrationTest {

    @Mock
    private ProfileService profileService;

    @InjectMocks
    private ProfileController profileController;

    private MockMvc mockMvc;
    private UserPrincipal testViewer;

    @BeforeEach
    void setUp() {
        testViewer = UserPrincipal.builder()
                .id(10L)
                .email("viewer@example.com")
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(profileController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        String authHeader = webRequest.getHeader("X-Mock-Auth");
                        if ("true".equalsIgnoreCase(authHeader)) {
                            return testViewer;
                        }
                        return null;
                    }
                })
                .build();
    }

    @Test
    @DisplayName("GET /api/profile/view/{userId} returns personal profile with viewer-specific follow metrics")
    void testGetProfileByUserId_AuthenticatedViewer() throws Exception {
        FullProfileResponse response = FullProfileResponse.builder()
                .userId(42L)
                .email("candidate@example.com")
                .fullName("Alex Morgan")
                .headline("Staff Software Engineer")
                .profileType("USER")
                .followEligible(true)
                .isFollowing(true)
                .followerCount(25L)
                .followingCount(10L)
                .build();

        when(profileService.getFullProfileByUserId(eq(42L), eq(testViewer))).thenReturn(response);

        mockMvc.perform(get("/api/profile/view/42")
                        .header("X-Mock-Auth", "true")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(42))
                .andExpect(jsonPath("$.data.profileType").value("USER"))
                .andExpect(jsonPath("$.data.followEligible").value(true))
                .andExpect(jsonPath("$.data.isFollowing").value(true))
                .andExpect(jsonPath("$.data.followerCount").value(25))
                .andExpect(jsonPath("$.data.followingCount").value(10));
    }

    @Test
    @DisplayName("GET /api/profile/view/{userId} returns profile for anonymous viewer with public counts and isFollowing false")
    void testGetProfileByUserId_AnonymousViewer() throws Exception {
        FullProfileResponse response = FullProfileResponse.builder()
                .userId(42L)
                .email("candidate@example.com")
                .fullName("Alex Morgan")
                .profileType("USER")
                .followEligible(true)
                .isFollowing(false)
                .followerCount(25L)
                .followingCount(0L)
                .build();

        when(profileService.getFullProfileByUserId(eq(42L), eq(null))).thenReturn(response);

        mockMvc.perform(get("/api/profile/view/42")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.isFollowing").value(false))
                .andExpect(jsonPath("$.data.followerCount").value(25));
    }

    @Test
    @DisplayName("Viewing own profile marks followEligible as false")
    void testGetProfileByUserId_OwnProfileNotEligibleForFollow() throws Exception {
        FullProfileResponse response = FullProfileResponse.builder()
                .userId(10L)
                .email("viewer@example.com")
                .profileType("USER")
                .followEligible(false)
                .isFollowing(false)
                .followerCount(15L)
                .followingCount(8L)
                .build();

        when(profileService.getFullProfileByUserId(eq(10L), eq(testViewer))).thenReturn(response);

        mockMvc.perform(get("/api/profile/view/10")
                        .header("X-Mock-Auth", "true")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followEligible").value(false));
    }

    @Test
    @DisplayName("GET /api/profile/view/{userId} returns 404 for non-existent profile")
    void testGetProfileByUserId_NotFound() throws Exception {
        when(profileService.getFullProfileByUserId(eq(999L), eq(testViewer)))
                .thenThrow(new ResourceNotFoundException("User", "id", 999L));

        mockMvc.perform(get("/api/profile/view/999")
                        .header("X-Mock-Auth", "true")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }
}
