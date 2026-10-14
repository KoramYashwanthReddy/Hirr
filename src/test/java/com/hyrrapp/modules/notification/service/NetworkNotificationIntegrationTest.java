package com.hyrrapp.modules.notification.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.follow.service.impl.FollowPersistenceHelper;
import com.hyrrapp.modules.follow.service.impl.FollowServiceImpl;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NetworkNotificationIntegrationTest {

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
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private FollowServiceImpl followService;

    private User followerUser;
    private User targetUser;
    private Company targetCompany;

    @BeforeEach
    void setUp() {
        lenient().when(profileIdentityService.toProfileType(any(TargetType.class)))
                .thenAnswer(inv -> ProfileType.valueOf(((TargetType) inv.getArgument(0)).name()));
        lenient().when(profileIdentityService.toTargetType(any(ProfileType.class)))
                .thenAnswer(inv -> TargetType.valueOf(((ProfileType) inv.getArgument(0)).name()));

        followerUser = User.builder().id(10L).name("Sarah Connor").email("sarah@example.com").build();
        targetUser = User.builder().id(20L).name("John Connor").email("john@example.com").build();
        targetCompany = Company.builder().id(100L).name("Cyberdyne Systems").build();
    }

    @Test
    @DisplayName("Following an eligible user dispatches NETWORK_NEW_FOLLOWER notification with actor metadata")
    void testFollowUser_dispatchesNetworkFollowerNotification() {
        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 10L, TargetType.USER, 20L)).thenReturn(false);
        when(followPersistenceHelper.saveFollowIdempotent(any())).thenReturn(true);
        when(userRepository.findById(10L)).thenReturn(Optional.of(followerUser));

        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 20L)).thenReturn(1L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, 10L)).thenReturn(1L);

        FollowStatusResponse status = followService.follow(ProfileIdentity.user(10L), ProfileIdentity.user(20L));

        assertThat(status).isNotNull();

        ArgumentCaptor<CreateNotificationCommand> captor = ArgumentCaptor.forClass(CreateNotificationCommand.class);
        verify(notificationService, times(1)).createNotification(captor.capture());

        CreateNotificationCommand command = captor.getValue();
        assertThat(command.getUserId()).isEqualTo(20L); // recipient
        assertThat(command.getType()).isEqualTo(NotificationType.NETWORK_NEW_FOLLOWER);
        assertThat(command.getTitle()).isEqualTo("New Follower");
        assertThat(command.getMessage()).contains("Sarah Connor started following your profile");
        assertThat(command.getRelatedResourceType()).isEqualTo(RelatedResourceType.NETWORK_PROFILE);
        assertThat(command.getRelatedResourceId()).isEqualTo(10L); // actor
    }

    @Test
    @DisplayName("Following a company notifies authorized company admins and owners with NETWORK_COMPANY_FOLLOWER")
    void testFollowCompany_notifiesCompanyAdmins() {
        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 10L, TargetType.COMPANY, 100L)).thenReturn(false);
        when(followPersistenceHelper.saveFollowIdempotent(any())).thenReturn(true);
        when(userRepository.findById(10L)).thenReturn(Optional.of(followerUser));

        User adminUser = User.builder().id(55L).name("Miles Dyson").build();
        CompanyMember adminMember = CompanyMember.builder()
                .id(1L)
                .user(adminUser)
                .company(targetCompany)
                .role(CompanyRole.COMPANY_ADMIN)
                .build();

        when(companyMemberRepository.findByCompanyId(100L)).thenReturn(List.of(adminMember));
        when(followRepository.countByTargetTypeAndTargetId(TargetType.COMPANY, 100L)).thenReturn(12L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, 10L)).thenReturn(2L);

        FollowStatusResponse status = followService.follow(ProfileIdentity.user(10L), ProfileIdentity.company(100L));

        assertThat(status).isNotNull();

        ArgumentCaptor<CreateNotificationCommand> captor = ArgumentCaptor.forClass(CreateNotificationCommand.class);
        verify(notificationService, times(1)).createNotification(captor.capture());

        CreateNotificationCommand command = captor.getValue();
        assertThat(command.getUserId()).isEqualTo(55L); // admin user
        assertThat(command.getType()).isEqualTo(NotificationType.NETWORK_COMPANY_FOLLOWER);
        assertThat(command.getTitle()).isEqualTo("New Company Follower");
        assertThat(command.getMessage()).contains("Sarah Connor started following your company");
        assertThat(command.getRelatedResourceType()).isEqualTo(RelatedResourceType.NETWORK_PROFILE);
        assertThat(command.getRelatedResourceId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("Unfollow operations never trigger notification creation")
    void testUnfollow_doesNotCreateNotification() {
        followService.unfollow(ProfileIdentity.user(10L), ProfileIdentity.user(20L));
        verify(notificationService, never()).createNotification(any());
    }

    @Test
    @DisplayName("Idempotent repeated follow does not dispatch duplicate notifications")
    void testRepeatedFollow_doesNotDispatchDuplicateNotification() {
        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 10L, TargetType.USER, 20L)).thenReturn(true); // already following

        followService.follow(ProfileIdentity.user(10L), ProfileIdentity.user(20L));
        verify(notificationService, never()).createNotification(any());
    }
}
