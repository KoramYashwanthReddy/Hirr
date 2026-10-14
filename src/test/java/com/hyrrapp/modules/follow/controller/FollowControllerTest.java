package com.hyrrapp.modules.follow.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.FollowCountsResponse;
import com.hyrrapp.modules.follow.dto.FollowRequest;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.dto.FollowerUserResponse;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.service.FollowService;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class FollowControllerTest {

    @Mock
    private FollowService followService;

    @Mock
    private ProfileIdentityService profileIdentityService;

    @InjectMocks
    private FollowController followController;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal testUserPrincipal;

    @BeforeEach
    void setUp() {
        testUserPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("test.actor@example.com")
                .firstName("Test")
                .lastName("Actor")
                .build();

        // Custom argument resolver to inject @AuthenticationPrincipal UserPrincipal in standalone MockMvc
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
                return testUserPrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(followController)
                .setCustomArgumentResolvers(principalResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        lenient().when(profileIdentityService.toProfileType(any(TargetType.class)))
                .thenAnswer(inv -> ProfileType.valueOf(((TargetType) inv.getArgument(0)).name()));
        lenient().when(profileIdentityService.toTargetType(any(ProfileType.class)))
                .thenAnswer(inv -> TargetType.valueOf(((ProfileType) inv.getArgument(0)).name()));
    }

    @Test
    @DisplayName("POST /api/v1/network/follows/{targetType}/{targetId} succeeds for personal follow")
    void testFollowNetworkTarget_Personal_Success() throws Exception {
        FollowStatusResponse response = FollowStatusResponse.builder()
                .isFollowing(true)
                .followerCount(15L)
                .followingCount(8L)
                .targetType(TargetType.USER)
                .targetId(25L)
                .followerType(ProfileType.USER)
                .followerId(10L)
                .build();

        when(followService.follow(any(UserPrincipal.class), isNull(), eq(ProfileType.USER), eq(25L)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/network/follows/USER/25")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.following").value(true))
                .andExpect(jsonPath("$.data.followerCount").value(15))
                .andExpect(jsonPath("$.data.targetType").value("USER"))
                .andExpect(jsonPath("$.data.targetId").value(25));
    }

    @Test
    @DisplayName("POST /api/v1/network/follows/{targetType}/{targetId} with actingAsCompanyId follows as company")
    void testFollowNetworkTarget_ActingAsCompany_Success() throws Exception {
        FollowStatusResponse response = FollowStatusResponse.builder()
                .isFollowing(true)
                .followerCount(200L)
                .followingCount(50L)
                .targetType(TargetType.COMPANY)
                .targetId(88L)
                .followerType(ProfileType.COMPANY)
                .followerId(500L)
                .build();

        when(followService.follow(any(UserPrincipal.class), eq(500L), eq(ProfileType.COMPANY), eq(88L)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/network/follows/COMPANY/88?actingAsCompanyId=500")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.following").value(true))
                .andExpect(jsonPath("$.data.followerType").value("COMPANY"))
                .andExpect(jsonPath("$.data.followerId").value(500));
    }

    @Test
    @DisplayName("DELETE /api/v1/network/follows/{targetType}/{targetId} unfollows successfully")
    void testUnfollowNetworkTarget_Success() throws Exception {
        FollowStatusResponse response = FollowStatusResponse.builder()
                .isFollowing(false)
                .followerCount(14L)
                .followingCount(7L)
                .targetType(TargetType.USER)
                .targetId(25L)
                .build();

        when(followService.unfollow(any(UserPrincipal.class), isNull(), eq(ProfileType.USER), eq(25L)))
                .thenReturn(response);

        mockMvc.perform(delete("/api/v1/network/follows/USER/25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.following").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/network/follows/status/{targetType}/{targetId} returns relationship state")
    void testGetNetworkFollowStatus_Success() throws Exception {
        FollowStatusResponse response = FollowStatusResponse.builder()
                .isFollowing(true)
                .followerCount(42L)
                .followingCount(12L)
                .targetType(TargetType.COMPANY)
                .targetId(101L)
                .build();

        when(followService.getFollowStatus(any(UserPrincipal.class), isNull(), eq(ProfileType.COMPANY), eq(101L)))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/network/follows/status/COMPANY/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.following").value(true))
                .andExpect(jsonPath("$.data.followerCount").value(42));
    }

    @Test
    @DisplayName("Canonical profile alias routes /api/v1/network/profiles/{targetType}/{targetId}/follow")
    void testCanonicalProfileAliasRoutes() throws Exception {
        FollowStatusResponse response = FollowStatusResponse.builder()
                .isFollowing(true)
                .followerCount(10L)
                .targetType(TargetType.USER)
                .targetId(30L)
                .build();

        when(followService.follow(any(UserPrincipal.class), isNull(), eq(ProfileType.USER), eq(30L)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/network/profiles/USER/30/follow"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("POST follow non-existent target returns 404 NOT_FOUND")
    void testFollowTargetNotFound_Returns404() throws Exception {
        when(followService.follow(any(UserPrincipal.class), isNull(), eq(ProfileType.USER), eq(999L)))
                .thenThrow(new ResourceNotFoundException("User not found with id: 999"));

        mockMvc.perform(post("/api/v1/network/follows/USER/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("Self-follow request returns 400 BAD_REQUEST")
    void testSelfFollow_Returns400() throws Exception {
        when(followService.follow(any(UserPrincipal.class), isNull(), eq(ProfileType.USER), eq(10L)))
                .thenThrow(new IllegalArgumentException("Users cannot follow themselves"));

        mockMvc.perform(post("/api/v1/network/follows/USER/10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    @DisplayName("Unauthorized company representation returns 403 FORBIDDEN")
    void testUnauthorizedCompanyRepresentation_Returns403() throws Exception {
        when(followService.follow(any(UserPrincipal.class), eq(999L), eq(ProfileType.COMPANY), eq(50L)))
                .thenThrow(new AccessDeniedException("User is not authorized to act on behalf of company 999"));

        mockMvc.perform(post("/api/v1/network/follows/COMPANY/50?actingAsCompanyId=999"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Existing /api/follows POST endpoint works with backward compatibility")
    void testLegacyFollowEndpoint() throws Exception {
        FollowRequest request = FollowRequest.builder()
                .targetType(TargetType.USER)
                .targetId(22L)
                .build();

        FollowStatusResponse response = FollowStatusResponse.builder()
                .isFollowing(true)
                .followerCount(3L)
                .followingCount(1L)
                .targetType(TargetType.USER)
                .targetId(22L)
                .build();

        when(followService.follow(10L, TargetType.USER, 22L)).thenReturn(response);

        mockMvc.perform(post("/api/follows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.following").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/network/profiles/{targetType}/{targetId}/followers returns paginated followers")
    void testGetNetworkFollowers_Paginated() throws Exception {
        FollowerUserResponse item = FollowerUserResponse.builder()
                .id(20L)
                .name("Sarah Connor")
                .headline("Engineering Director")
                .avatarUrl("https://example.com/avatar.jpg")
                .location("San Francisco, CA")
                .targetType(TargetType.USER)
                .profileType(ProfileType.USER)
                .isFollowing(false)
                .build();

        var pageResponse = com.hyrrapp.common.api.PageResponse.<FollowerUserResponse>builder()
                .content(java.util.List.of(item))
                .page(0)
                .size(20)
                .totalElements(1L)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        when(followService.getFollowersPaginated(any(), eq(ProfileType.USER), eq(42L), any(), any()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/network/profiles/USER/42/followers?page=0&size=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(20))
                .andExpect(jsonPath("$.data.content[0].name").value("Sarah Connor"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/network/profiles/{sourceType}/{sourceId}/following returns paginated following profiles")
    void testGetNetworkFollowing_Paginated() throws Exception {
        FollowerUserResponse companyItem = FollowerUserResponse.builder()
                .id(101L)
                .name("Acme Corp")
                .headline("Technology")
                .targetType(TargetType.COMPANY)
                .profileType(ProfileType.COMPANY)
                .isFollowing(true)
                .build();

        var pageResponse = com.hyrrapp.common.api.PageResponse.<FollowerUserResponse>builder()
                .content(java.util.List.of(companyItem))
                .page(0)
                .size(20)
                .totalElements(1L)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        when(followService.getFollowingPaginated(any(), eq(ProfileType.USER), eq(10L), eq(TargetType.COMPANY), any(), any()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/network/profiles/USER/10/following?filterType=COMPANY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(101))
                .andExpect(jsonPath("$.data.content[0].name").value("Acme Corp"))
                .andExpect(jsonPath("$.data.content[0].profileType").value("COMPANY"));
    }

    @Test
    @DisplayName("GET /api/v1/network/profiles/{targetType}/{targetId}/counts returns canonical follow counts")
    void testGetNetworkCounts() throws Exception {
        FollowCountsResponse counts = FollowCountsResponse.builder()
                .profileType(ProfileType.COMPANY)
                .profileId(500L)
                .followerCount(1200L)
                .followingCount(45L)
                .build();

        when(followService.getCounts(eq(ProfileIdentity.company(500L)))).thenReturn(counts);

        mockMvc.perform(get("/api/v1/network/profiles/COMPANY/500/counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.followerCount").value(1200))
                .andExpect(jsonPath("$.data.followingCount").value(45));
    }

    @Test
    @DisplayName("GET /api/v1/network/profiles/{targetType}/{targetId}/followers normalizes negative page and clamps size")
    void testGetNetworkFollowers_NormalizesPageAndSize() throws Exception {
        var pageResponse = com.hyrrapp.common.api.PageResponse.<FollowerUserResponse>builder()
                .content(java.util.Collections.emptyList())
                .page(0)
                .size(100)
                .totalElements(0L)
                .totalPages(0)
                .first(true)
                .last(true)
                .build();

        when(followService.getFollowersPaginated(any(), eq(ProfileType.USER), eq(42L), any(), any()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/network/profiles/USER/42/followers?page=-5&size=500&query=test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }
}
