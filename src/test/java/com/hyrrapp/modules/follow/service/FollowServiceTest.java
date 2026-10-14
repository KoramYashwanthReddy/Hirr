package com.hyrrapp.modules.follow.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.FollowCountsResponse;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.follow.service.impl.FollowPersistenceHelper;
import com.hyrrapp.modules.follow.service.impl.FollowServiceImpl;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FollowServiceTest {

    @Mock
    private FollowRepository followRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private ProfileIdentityService profileIdentityService;

    @Mock
    private FollowPersistenceHelper followPersistenceHelper;

    @Mock
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @Mock
    private com.hyrrapp.modules.follow.repository.BlockRepository blockRepository;

    @InjectMocks
    private FollowServiceImpl followService;

    @BeforeEach
    void setUp() {
        lenient().when(profileIdentityService.toProfileType(any(TargetType.class)))
                .thenAnswer(inv -> ProfileType.valueOf(((TargetType) inv.getArgument(0)).name()));
        lenient().when(profileIdentityService.toTargetType(any(ProfileType.class)))
                .thenAnswer(inv -> TargetType.valueOf(((ProfileType) inv.getArgument(0)).name()));

        lenient().doAnswer(inv -> {
            ProfileIdentity a = inv.getArgument(0);
            ProfileIdentity b = inv.getArgument(1);
            if (a.getType() == b.getType() && a.getId().equals(b.getId())) {
                throw new IllegalArgumentException("Users cannot follow themselves: " + a.getType() + ":" + a.getId() + " cannot follow itself");
            }
            return null;
        }).when(profileIdentityService).validateNotSelfFollow(any(), any());

        lenient().when(profileIdentityService.validateTargetProfile(any(), any()))
                .thenAnswer(inv -> ProfileIdentity.of(inv.getArgument(0), inv.getArgument(1)));

        lenient().when(profileIdentityService.validateActorProfile(any(), any()))
                .thenAnswer(inv -> ProfileIdentity.of(inv.getArgument(0), inv.getArgument(1)));

        lenient().doNothing().when(profileIdentityService).validateProfileListAccess(any(), any(), any());

        lenient().when(followPersistenceHelper.saveFollowIdempotent(any())).thenReturn(true);
    }

    @Test
    @DisplayName("Successfully follow another user (USER -> USER)")
    void testFollowUser_Success() {
        Long followerId = 10L;
        Long targetUserId = 20L;

        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, followerId, TargetType.USER, targetUserId)).thenReturn(false);

        User followerUser = User.builder().id(followerId).name("Alice Smith").build();
        when(userRepository.findById(followerId)).thenReturn(Optional.of(followerUser));

        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, targetUserId)).thenReturn(1L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, followerId)).thenReturn(5L);

        FollowStatusResponse response = followService.follow(followerId, TargetType.USER, targetUserId);

        assertThat(response).isNotNull();
        assertThat(response.isFollowing()).isFalse(); // before query mocked; newly saved
        assertThat(response.getFollowerCount()).isEqualTo(1L);
        assertThat(response.getFollowingCount()).isEqualTo(5L);
        verify(followPersistenceHelper, times(1)).saveFollowIdempotent(any(Follow.class));
    }

    @Test
    @DisplayName("Self-follow must be rejected with IllegalArgumentException")
    void testFollow_SelfFollow_ThrowsException() {
        Long userId = 15L;

        assertThatThrownBy(() -> followService.follow(userId, TargetType.USER, userId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Users cannot follow themselves");

        verify(followPersistenceHelper, never()).saveFollowIdempotent(any());
    }

    @Test
    @DisplayName("Following an already-followed entity is idempotent")
    void testFollow_AlreadyFollowing_Idempotent() {
        Long followerId = 10L;
        Long targetId = 20L;

        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, followerId, TargetType.USER, targetId)).thenReturn(true);

        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, targetId)).thenReturn(3L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, followerId)).thenReturn(2L);

        FollowStatusResponse response = followService.follow(followerId, TargetType.USER, targetId);

        assertThat(response).isNotNull();
        assertThat(response.isFollowing()).isTrue();
        verify(followPersistenceHelper, never()).saveFollowIdempotent(any());
    }

    @Test
    @DisplayName("Successfully follow a company (USER -> COMPANY)")
    void testFollowCompany_Success() {
        Long followerId = 10L;
        Long companyId = 101L;

        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, followerId, TargetType.COMPANY, companyId)).thenReturn(false);

        when(followRepository.countByTargetTypeAndTargetId(TargetType.COMPANY, companyId)).thenReturn(250L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, followerId)).thenReturn(8L);

        FollowStatusResponse response = followService.follow(followerId, TargetType.COMPANY, companyId);

        assertThat(response).isNotNull();
        assertThat(response.getTargetType()).isEqualTo(TargetType.COMPANY);
        assertThat(response.getTargetId()).isEqualTo(companyId);
        verify(followPersistenceHelper, times(1)).saveFollowIdempotent(any(Follow.class));
        verify(notificationService, never()).createNotification(any());
    }

    @Test
    @DisplayName("Canonical follow method with ProfileIdentity parameters")
    void testCanonicalFollow_Success() {
        ProfileIdentity follower = ProfileIdentity.company(50L);
        ProfileIdentity target = ProfileIdentity.user(80L);

        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.COMPANY, 50L, TargetType.USER, 80L)).thenReturn(false);

        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 80L)).thenReturn(10L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.COMPANY, 50L)).thenReturn(4L);

        FollowStatusResponse response = followService.follow(follower, target);

        assertThat(response).isNotNull();
        assertThat(response.getTargetType()).isEqualTo(TargetType.USER);
        assertThat(response.getTargetId()).isEqualTo(80L);
        assertThat(response.getFollowerType()).isEqualTo(ProfileType.COMPANY);
        assertThat(response.getFollowerId()).isEqualTo(50L);
        verify(followPersistenceHelper, times(1)).saveFollowIdempotent(any(Follow.class));
    }

    @Test
    @DisplayName("Concurrent follow request handles collision cleanly without exception")
    void testFollow_ConcurrentCollision_IdempotentRecovery() {
        ProfileIdentity follower = ProfileIdentity.user(12L);
        ProfileIdentity target = ProfileIdentity.user(34L);

        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 12L, TargetType.USER, 34L))
                .thenReturn(false) // First check: not following yet
                .thenReturn(true);  // Status re-query: now following

        // Persistence helper simulated unique constraint collision
        when(followPersistenceHelper.saveFollowIdempotent(any())).thenReturn(false);

        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 34L)).thenReturn(5L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, 12L)).thenReturn(3L);

        FollowStatusResponse response = followService.follow(follower, target);

        assertThat(response).isNotNull();
        assertThat(response.isFollowing()).isTrue();
        verify(notificationService, never()).createNotification(any());
    }

    @Test
    @DisplayName("Successfully unfollow an entity")
    void testUnfollow_Success() {
        Long followerId = 10L;
        Long targetId = 20L;

        FollowStatusResponse response = followService.unfollow(followerId, TargetType.USER, targetId);

        assertThat(response).isNotNull();
        verify(followRepository, times(1)).deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, followerId, TargetType.USER, targetId);
    }

    @Test
    @DisplayName("Unfollowing an entity that is not followed is idempotent")
    void testUnfollow_NotFollowing_Idempotent() {
        Long followerId = 10L;
        Long targetId = 20L;

        FollowStatusResponse response = followService.unfollow(followerId, TargetType.USER, targetId);

        assertThat(response).isNotNull();
        verify(followRepository, times(1)).deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, followerId, TargetType.USER, targetId);
    }

    @Test
    @DisplayName("Toggle follow switches status correctly")
    void testToggleFollow() {
        Long followerId = 10L;
        Long targetId = 20L;

        // When currently not following -> toggles to follow
        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, followerId, TargetType.USER, targetId)).thenReturn(false);

        User followerUser = User.builder().id(followerId).name("Alice Smith").build();
        when(userRepository.findById(followerId)).thenReturn(Optional.of(followerUser));

        followService.toggleFollow(followerId, TargetType.USER, targetId);
        verify(followPersistenceHelper, times(1)).saveFollowIdempotent(any(Follow.class));

        // When currently following -> toggles to unfollow
        reset(followRepository);
        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, followerId, TargetType.USER, targetId)).thenReturn(true);

        followService.toggleFollow(followerId, TargetType.USER, targetId);
        verify(followRepository, times(1)).deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, followerId, TargetType.USER, targetId);
    }

    @Test
    @DisplayName("Follow counts are correctly retrieved")
    void testGetCounts() {
        Long userId = 10L;
        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, userId)).thenReturn(42L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, userId)).thenReturn(88L);

        FollowCountsResponse counts = followService.getCounts(userId);

        assertThat(counts).isNotNull();
        assertThat(counts.getFollowerCount()).isEqualTo(42L);
        assertThat(counts.getFollowingCount()).isEqualTo(88L);
    }

    @Test
    @DisplayName("getFollowersPaginated retrieves paginated followers with batch profile resolution")
    void testGetFollowersPaginated() {
        Long targetId = 100L;
        ProfileIdentity target = ProfileIdentity.user(targetId);
        when(profileIdentityService.validateTargetProfile(ProfileType.USER, targetId)).thenReturn(target);
        when(profileIdentityService.toTargetType(ProfileType.USER)).thenReturn(TargetType.USER);

        Follow follow1 = Follow.builder()
                .id(1L)
                .followerType(ProfileType.USER)
                .followerId(10L)
                .targetType(TargetType.USER)
                .targetId(targetId)
                .createdAt(LocalDateTime.now())
                .build();

        org.springframework.data.domain.Page<Follow> followPage =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of(follow1));
        when(followRepository.findByTargetTypeAndTargetId(eq(TargetType.USER), eq(targetId), any()))
                .thenReturn(followPage);

        User followerUser = User.builder()
                .id(10L)
                .name("Diana Prince")
                .active(true)
                .deleted(false)
                .build();
        when(userRepository.findAllById(java.util.List.of(10L))).thenReturn(java.util.List.of(followerUser));
        when(companyRepository.findAllById(java.util.Collections.emptyList())).thenReturn(java.util.Collections.emptyList());

        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        var result = followService.getFollowersPaginated(null, ProfileType.USER, targetId, pageable, null);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(10L);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Diana Prince");
        assertThat(result.getContent().get(0).getProfileType()).isEqualTo(ProfileType.USER);
    }

    @Test
    @DisplayName("getFollowingPaginated retrieves paginated following profiles and applies filterType")
    void testGetFollowingPaginated() {
        Long sourceId = 50L;
        ProfileIdentity source = ProfileIdentity.user(sourceId);
        when(profileIdentityService.validateTargetProfile(ProfileType.USER, sourceId)).thenReturn(source);

        Follow followCompany = Follow.builder()
                .id(2L)
                .followerType(ProfileType.USER)
                .followerId(sourceId)
                .targetType(TargetType.COMPANY)
                .targetId(500L)
                .createdAt(LocalDateTime.now())
                .build();

        org.springframework.data.domain.Page<Follow> followPage =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of(followCompany));
        when(followRepository.findByFollowerTypeAndFollowerIdAndTargetType(
                eq(ProfileType.USER), eq(sourceId), eq(TargetType.COMPANY), any()))
                .thenReturn(followPage);

        com.hyrrapp.modules.superadmin.entity.Company company = com.hyrrapp.modules.superadmin.entity.Company.builder()
                .id(500L)
                .name("Global Logistics Inc")
                .industry("Logistics & Supply Chain")
                .deleted(false)
                .build();
        when(userRepository.findAllById(java.util.Collections.emptyList())).thenReturn(java.util.Collections.emptyList());
        when(companyRepository.findAllById(java.util.List.of(500L))).thenReturn(java.util.List.of(company));

        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        var result = followService.getFollowingPaginated(null, ProfileType.USER, sourceId, TargetType.COMPANY, pageable, null);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(500L);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Global Logistics Inc");
        assertThat(result.getContent().get(0).getProfileType()).isEqualTo(ProfileType.COMPANY);
    }

    @Test
    @DisplayName("getFollowersPaginated resolves isFollowing correctly for authenticated viewer")
    void testGetFollowersPaginated_WithAuthenticatedViewer_ResolvesIsFollowing() {
        Long targetId = 100L;
        ProfileIdentity target = ProfileIdentity.user(targetId);
        when(profileIdentityService.validateTargetProfile(ProfileType.USER, targetId)).thenReturn(target);
        when(profileIdentityService.toTargetType(ProfileType.USER)).thenReturn(TargetType.USER);

        Follow follow1 = Follow.builder()
                .id(1L)
                .followerType(ProfileType.USER)
                .followerId(10L)
                .targetType(TargetType.USER)
                .targetId(targetId)
                .createdAt(LocalDateTime.now())
                .build();

        org.springframework.data.domain.Page<Follow> followPage =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of(follow1));
        when(followRepository.findByTargetTypeAndTargetId(eq(TargetType.USER), eq(targetId), any()))
                .thenReturn(followPage);

        User followerUser = User.builder().id(10L).name("Bruce Wayne").active(true).deleted(false).build();
        when(userRepository.findAllById(java.util.List.of(10L))).thenReturn(java.util.List.of(followerUser));

        UserPrincipal viewer = UserPrincipal.builder().id(999L).email("viewer@example.com").build();
        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 999L, TargetType.USER, 10L)).thenReturn(true);

        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        var result = followService.getFollowersPaginated(viewer, ProfileType.USER, targetId, pageable, null);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getIsFollowing()).isTrue();
    }

    @Test
    @DisplayName("getFollowersPaginated filters followers by public search query")
    void testGetFollowersPaginated_WithSearchQuery_FiltersByName() {
        Long targetId = 100L;
        ProfileIdentity target = ProfileIdentity.user(targetId);
        when(profileIdentityService.validateTargetProfile(ProfileType.USER, targetId)).thenReturn(target);
        when(profileIdentityService.toTargetType(ProfileType.USER)).thenReturn(TargetType.USER);

        Follow f1 = Follow.builder().id(1L).followerType(ProfileType.USER).followerId(10L).targetType(TargetType.USER).targetId(targetId).build();
        Follow f2 = Follow.builder().id(2L).followerType(ProfileType.USER).followerId(20L).targetType(TargetType.USER).targetId(targetId).build();

        org.springframework.data.domain.Page<Follow> followPage =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of(f1, f2));
        when(followRepository.findByTargetTypeAndTargetId(eq(TargetType.USER), eq(targetId), any()))
                .thenReturn(followPage);

        User u1 = User.builder().id(10L).name("Alice Wonder").active(true).deleted(false).build();
        User u2 = User.builder().id(20L).name("Bob Builder").active(true).deleted(false).build();
        when(userRepository.findAllById(java.util.List.of(10L, 20L))).thenReturn(java.util.List.of(u1, u2));

        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        var result = followService.getFollowersPaginated(null, ProfileType.USER, targetId, pageable, "wonder");

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Alice Wonder");
    }

    @Test
    @DisplayName("getFollowersPaginated excludes deleted and inactive user profiles")
    void testGetFollowersPaginated_ExcludesDeletedOrInactiveProfiles() {
        Long targetId = 100L;
        ProfileIdentity target = ProfileIdentity.user(targetId);
        when(profileIdentityService.validateTargetProfile(ProfileType.USER, targetId)).thenReturn(target);
        when(profileIdentityService.toTargetType(ProfileType.USER)).thenReturn(TargetType.USER);

        Follow f1 = Follow.builder().id(1L).followerType(ProfileType.USER).followerId(10L).targetType(TargetType.USER).targetId(targetId).build();
        Follow f2 = Follow.builder().id(2L).followerType(ProfileType.USER).followerId(20L).targetType(TargetType.USER).targetId(targetId).build();

        org.springframework.data.domain.Page<Follow> followPage =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of(f1, f2));
        when(followRepository.findByTargetTypeAndTargetId(eq(TargetType.USER), eq(targetId), any()))
                .thenReturn(followPage);

        User activeUser = User.builder().id(10L).name("Active User").active(true).deleted(false).build();
        User deletedUser = User.builder().id(20L).name("Deleted User").active(true).deleted(true).build();
        when(userRepository.findAllById(java.util.List.of(10L, 20L))).thenReturn(java.util.List.of(activeUser, deletedUser));

        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        var result = followService.getFollowersPaginated(null, ProfileType.USER, targetId, pageable, null);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("getFollowersPaginated for COMPANY target retrieves both user and company followers")
    void testGetFollowersPaginated_TargetCompany_WithMixedFollowers() {
        Long companyTargetId = 200L;
        ProfileIdentity target = ProfileIdentity.company(companyTargetId);
        when(profileIdentityService.validateTargetProfile(ProfileType.COMPANY, companyTargetId)).thenReturn(target);
        when(profileIdentityService.toTargetType(ProfileType.COMPANY)).thenReturn(TargetType.COMPANY);

        Follow userFollower = Follow.builder().id(1L).followerType(ProfileType.USER).followerId(10L).targetType(TargetType.COMPANY).targetId(companyTargetId).build();
        Follow companyFollower = Follow.builder().id(2L).followerType(ProfileType.COMPANY).followerId(50L).targetType(TargetType.COMPANY).targetId(companyTargetId).build();

        org.springframework.data.domain.Page<Follow> followPage =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of(userFollower, companyFollower));
        when(followRepository.findByTargetTypeAndTargetId(eq(TargetType.COMPANY), eq(companyTargetId), any()))
                .thenReturn(followPage);

        User u = User.builder().id(10L).name("John Doe").active(true).deleted(false).build();
        Company c = Company.builder().id(50L).name("Partner Corp").industry("Fintech").deleted(false).build();

        when(userRepository.findAllById(java.util.List.of(10L))).thenReturn(java.util.List.of(u));
        when(companyRepository.findAllById(java.util.List.of(50L))).thenReturn(java.util.List.of(c));

        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        var result = followService.getFollowersPaginated(null, ProfileType.COMPANY, companyTargetId, pageable, null);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent().get(0).getProfileType()).isEqualTo(ProfileType.USER);
        assertThat(result.getContent().get(0).getName()).isEqualTo("John Doe");
        assertThat(result.getContent().get(1).getProfileType()).isEqualTo(ProfileType.COMPANY);
        assertThat(result.getContent().get(1).getName()).isEqualTo("Partner Corp");
    }

    @Test
    @DisplayName("getFollowingPaginated for COMPANY source retrieves followed profiles")
    void testGetFollowingPaginated_SourceCompany_Success() {
        Long companySourceId = 300L;
        ProfileIdentity source = ProfileIdentity.company(companySourceId);
        when(profileIdentityService.validateTargetProfile(ProfileType.COMPANY, companySourceId)).thenReturn(source);

        Follow followUser = Follow.builder().id(1L).followerType(ProfileType.COMPANY).followerId(companySourceId).targetType(TargetType.USER).targetId(88L).build();

        org.springframework.data.domain.Page<Follow> followPage =
                new org.springframework.data.domain.PageImpl<>(java.util.List.of(followUser));
        when(followRepository.findByFollowerTypeAndFollowerId(eq(ProfileType.COMPANY), eq(companySourceId), any()))
                .thenReturn(followPage);

        User u = User.builder().id(88L).name("Jane Lead").active(true).deleted(false).build();
        when(userRepository.findAllById(java.util.List.of(88L))).thenReturn(java.util.List.of(u));
        when(companyRepository.findAllById(java.util.Collections.emptyList())).thenReturn(java.util.Collections.emptyList());

        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        var result = followService.getFollowingPaginated(null, ProfileType.COMPANY, companySourceId, null, pageable, null);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(88L);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Jane Lead");
        assertThat(result.getContent().get(0).getProfileType()).isEqualTo(ProfileType.USER);
    }
}
