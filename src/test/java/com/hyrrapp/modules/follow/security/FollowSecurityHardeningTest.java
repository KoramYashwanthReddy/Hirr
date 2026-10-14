package com.hyrrapp.modules.follow.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.controller.FollowController;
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

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class FollowSecurityHardeningTest {

    @Mock
    private FollowService followService;

    @Mock
    private ProfileIdentityService profileIdentityService;

    @InjectMocks
    private FollowController followController;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal currentPrincipal;

    @BeforeEach
    void setUp() {
        currentPrincipal = null;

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
                return currentPrincipal;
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

    // =========================================================================
    // 1. Authentication & Anonymous Access Hardening
    // =========================================================================

    @Test
    @DisplayName("Unauthenticated actor cannot follow personal or company targets")
    void testUnauthenticated_FollowRejected_401() throws Exception {
        currentPrincipal = null;

        mockMvc.perform(post("/api/v1/network/follows/USER/20"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(delete("/api/v1/network/follows/USER/20"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        FollowRequest req = FollowRequest.builder().targetType(TargetType.USER).targetId(20L).build();
        mockMvc.perform(post("/api/follows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/follows/toggle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/follows/following"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/users/20/follow"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Unauthenticated caller attempting to act as company in status query is rejected")
    void testUnauthenticated_ActingAsCompany_StatusCheck_401() throws Exception {
        currentPrincipal = null;

        mockMvc.perform(get("/api/v1/network/follows/status/USER/25?actingAsCompanyId=100"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    // =========================================================================
    // 2. IDOR & Relationship Manipulation Protection
    // =========================================================================

    @Test
    @DisplayName("Authenticated User A operates strictly under their own identity, preventing IDOR")
    void testIDORProtection_UserA_CannotImpersonateUserB() throws Exception {
        currentPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("user.a@example.com")
                .role(Role.USER)
                .build();

        FollowStatusResponse statusResp = FollowStatusResponse.builder()
                .isFollowing(true)
                .followerCount(5L)
                .followingCount(2L)
                .targetType(TargetType.USER)
                .targetId(20L)
                .followerType(ProfileType.USER)
                .followerId(10L)
                .build();

        when(followService.follow(eq(currentPrincipal), isNull(), eq(ProfileType.USER), eq(20L)))
                .thenReturn(statusResp);

        mockMvc.perform(post("/api/v1/network/follows/USER/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.followerId").value(10));

        // Verify that followService was invoked strictly with User A's principal
        verify(followService, times(1)).follow(eq(currentPrincipal), isNull(), eq(ProfileType.USER), eq(20L));
    }

    @Test
    @DisplayName("User A attempting to unfollow a relationship triggers deletion strictly for User A")
    void testIDORProtection_UnfollowScopedToActingUser() throws Exception {
        currentPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("user.a@example.com")
                .role(Role.USER)
                .build();

        FollowStatusResponse unfollowResp = FollowStatusResponse.builder()
                .isFollowing(false)
                .followerCount(4L)
                .followingCount(1L)
                .targetType(TargetType.USER)
                .targetId(20L)
                .build();

        when(followService.unfollow(eq(currentPrincipal), isNull(), eq(ProfileType.USER), eq(20L)))
                .thenReturn(unfollowResp);

        mockMvc.perform(delete("/api/v1/network/follows/USER/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.following").value(false));

        verify(followService).unfollow(eq(currentPrincipal), isNull(), eq(ProfileType.USER), eq(20L));
    }

    // =========================================================================
    // 3. Privacy & Restricted List Access Protection
    // =========================================================================

    @Test
    @DisplayName("Access to private user's followers list is denied for third-party viewer")
    void testPrivateUserProfile_FollowersList_DeniedForThirdParty() throws Exception {
        currentPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("third.party@example.com")
                .role(Role.USER)
                .build();

        when(followService.getFollowersPaginated(any(), eq(ProfileType.USER), eq(55L), any(), any()))
                .thenThrow(new AccessDeniedException("User profile is private: followers and following lists are restricted to the account owner"));

        mockMvc.perform(get("/api/v1/network/profiles/USER/55/followers"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Access to private user's following list is denied for anonymous viewer")
    void testPrivateUserProfile_FollowingList_DeniedForAnonymous() throws Exception {
        currentPrincipal = null;

        when(followService.getFollowingPaginated(isNull(), eq(ProfileType.USER), eq(55L), isNull(), any(), any()))
                .thenThrow(new AccessDeniedException("User profile is private: followers and following lists are restricted to the account owner"));

        mockMvc.perform(get("/api/v1/network/profiles/USER/55/following"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Access to private user's followers list is allowed for profile owner")
    void testPrivateUserProfile_FollowersList_AllowedForOwner() throws Exception {
        currentPrincipal = UserPrincipal.builder()
                .id(55L)
                .email("owner@example.com")
                .role(Role.USER)
                .build();

        FollowerUserResponse item = FollowerUserResponse.builder()
                .id(10L)
                .name("Alice")
                .headline("Developer")
                .targetType(TargetType.USER)
                .profileType(ProfileType.USER)
                .build();

        PageResponse<FollowerUserResponse> pageResponse = PageResponse.<FollowerUserResponse>builder()
                .content(List.of(item))
                .page(0)
                .size(20)
                .totalElements(1L)
                .totalPages(1)
                .build();

        when(followService.getFollowersPaginated(eq(currentPrincipal), eq(ProfileType.USER), eq(55L), any(), isNull()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/network/profiles/USER/55/followers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(10));
    }

    @Test
    @DisplayName("Access to private user's followers list is allowed for platform Admin")
    void testPrivateUserProfile_FollowersList_AllowedForAdmin() throws Exception {
        currentPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .build();

        PageResponse<FollowerUserResponse> emptyResponse = PageResponse.<FollowerUserResponse>builder()
                .content(Collections.emptyList())
                .page(0)
                .size(20)
                .totalElements(0L)
                .build();

        when(followService.getFollowersPaginated(eq(currentPrincipal), eq(ProfileType.USER), eq(55L), any(), isNull()))
                .thenReturn(emptyResponse);

        mockMvc.perform(get("/api/v1/network/profiles/USER/55/followers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // =========================================================================
    // 4. Company Representation & Role-Based Authorization
    // =========================================================================

    @Test
    @DisplayName("Authorized company representative operates on behalf of company")
    void testCompanyRepresentative_AuthorizedAccess_Success() throws Exception {
        currentPrincipal = UserPrincipal.builder()
                .id(7L)
                .email("owner@corp.com")
                .role(Role.COMPANY_OWNER)
                .build();

        FollowStatusResponse companyResp = FollowStatusResponse.builder()
                .isFollowing(true)
                .followerCount(100L)
                .followingCount(25L)
                .targetType(TargetType.USER)
                .targetId(50L)
                .followerType(ProfileType.COMPANY)
                .followerId(100L)
                .build();

        when(followService.follow(eq(currentPrincipal), eq(100L), eq(ProfileType.USER), eq(50L)))
                .thenReturn(companyResp);

        mockMvc.perform(post("/api/v1/network/follows/USER/50?actingAsCompanyId=100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.followerType").value("COMPANY"))
                .andExpect(jsonPath("$.data.followerId").value(100));
    }

    @Test
    @DisplayName("Unauthorized user attempting to act on behalf of company is rejected with 403")
    void testCompanyRepresentative_UnauthorizedCompany_Forbidden() throws Exception {
        currentPrincipal = UserPrincipal.builder()
                .id(7L)
                .email("attacker@example.com")
                .role(Role.USER)
                .build();

        when(followService.follow(eq(currentPrincipal), eq(200L), eq(ProfileType.USER), eq(50L)))
                .thenThrow(new AccessDeniedException("User 7 is not a member of company 200"));

        mockMvc.perform(post("/api/v1/network/follows/USER/50?actingAsCompanyId=200"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    // =========================================================================
    // 5. Input Validation & Abuse Prevention
    // =========================================================================

    @Test
    @DisplayName("Invalid, zero, or negative IDs return 400 BAD_REQUEST")
    void testInputValidation_NegativeOrZeroIds_400() throws Exception {
        currentPrincipal = UserPrincipal.builder().id(10L).build();

        mockMvc.perform(post("/api/v1/network/follows/USER/-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        mockMvc.perform(delete("/api/v1/network/follows/USER/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        mockMvc.perform(get("/api/v1/network/profiles/USER/0/counts"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        mockMvc.perform(get("/api/follows/counts/-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    @DisplayName("Unbounded search query length is rejected with 400 BAD_REQUEST")
    void testInputValidation_ExcessiveSearchQuery_400() throws Exception {
        currentPrincipal = UserPrincipal.builder().id(10L).build();
        String longQuery = "a".repeat(105);

        mockMvc.perform(get("/api/v1/network/profiles/USER/20/followers?query=" + longQuery))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(containsString("100 characters")));
    }

    @Test
    @DisplayName("Self-follow attempt is prohibited and returns 400 BAD_REQUEST")
    void testSelfFollow_Prohibited_400() throws Exception {
        currentPrincipal = UserPrincipal.builder().id(10L).build();

        when(followService.follow(eq(currentPrincipal), isNull(), eq(ProfileType.USER), eq(10L)))
                .thenThrow(new IllegalArgumentException("Users cannot follow themselves: USER:10 cannot follow itself"));

        mockMvc.perform(post("/api/v1/network/follows/USER/10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(containsString("cannot follow itself")));
    }

    // =========================================================================
    // 6. DTO Protection & Sensitive Data Non-Disclosure
    // =========================================================================

    @Test
    @DisplayName("FollowerUserResponse DTO exposes public profile fields without private credentials or internal data")
    void testDTOProtection_NoSensitiveFieldsLeaked() throws Exception {
        currentPrincipal = UserPrincipal.builder().id(1L).build();

        FollowerUserResponse safeItem = FollowerUserResponse.builder()
                .id(42L)
                .name("Secure Candidate")
                .headline("Senior Security Architect")
                .avatarUrl("https://cdn.hyrrapp.com/avatar.jpg")
                .location("New York, NY")
                .targetType(TargetType.USER)
                .profileType(ProfileType.USER)
                .isFollowing(true)
                .followedAt(LocalDateTime.now())
                .build();

        PageResponse<FollowerUserResponse> pageResponse = PageResponse.<FollowerUserResponse>builder()
                .content(List.of(safeItem))
                .page(0)
                .size(20)
                .totalElements(1L)
                .totalPages(1)
                .build();

        when(followService.getFollowersPaginated(any(), eq(ProfileType.USER), eq(100L), any(), isNull()))
                .thenReturn(pageResponse);

        String jsonResponse = mockMvc.perform(get("/api/v1/network/profiles/USER/100/followers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].name").value("Secure Candidate"))
                .andExpect(jsonPath("$.data.content[0].password").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].email").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].token").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].phone").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].taxIdEin").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(jsonResponse)
                .doesNotContain("password")
                .doesNotContain("hash")
                .doesNotContain("secret")
                .doesNotContain("taxId");
    }

    @Test
    @DisplayName("Relationship count endpoint validates target eligibility and does not leak relationship records")
    void testCountEndpoint_TargetEligibilityAndNonDisclosure() throws Exception {
        // Non-existent target returns 404
        when(followService.getCounts(eq(ProfileIdentity.user(99999L))))
                .thenThrow(new ResourceNotFoundException("Target user not found with id: 99999"));

        mockMvc.perform(get("/api/v1/network/profiles/USER/99999/counts"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // Deleted or inactive target returns 400
        when(followService.getCounts(eq(ProfileIdentity.user(88888L))))
                .thenThrow(new BadRequestException("Target user account is inactive or deleted"));

        mockMvc.perform(get("/api/v1/network/profiles/USER/88888/counts"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }
}
