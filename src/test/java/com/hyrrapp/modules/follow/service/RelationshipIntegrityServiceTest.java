package com.hyrrapp.modules.follow.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.BlockRequest;
import com.hyrrapp.modules.follow.dto.BlockedProfileResponse;
import com.hyrrapp.modules.follow.dto.ProfileReportRequest;
import com.hyrrapp.modules.follow.entity.Block;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.BlockRepository;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.follow.service.impl.RelationshipIntegrityServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RelationshipIntegrityServiceTest {

    @Mock
    private BlockRepository blockRepository;

    @Mock
    private FollowRepository followRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private ModerationReportRepository moderationReportRepository;

    @InjectMocks
    private RelationshipIntegrityServiceImpl relationshipIntegrityService;

    private UserPrincipal actorPrincipal;

    @BeforeEach
    void setUp() {
        actorPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("user@test.com")
                .build();
    }

    @Test
    @DisplayName("Block self throws IllegalArgumentException")
    void testBlock_Self_ThrowsException() {
        BlockRequest request = BlockRequest.builder()
                .targetId(1L)
                .targetType(ProfileType.USER)
                .reason("Self block attempt")
                .build();

        assertThatThrownBy(() -> relationshipIntegrityService.block(actorPrincipal, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Users cannot block themselves");
    }

    @Test
    @DisplayName("Block user successfully severs bidirectional follow relationships")
    void testBlock_User_Success_SeversFollows() {
        Long targetUserId = 2L;
        BlockRequest request = BlockRequest.builder()
                .targetId(targetUserId)
                .targetType(ProfileType.USER)
                .reason("Spam behavior")
                .build();

        User targetUser = User.builder().id(targetUserId).name("Target User").build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        when(blockRepository.findByBlockerTypeAndBlockerIdAndBlockedTypeAndBlockedId(
                ProfileType.USER, 1L, ProfileType.USER, targetUserId)).thenReturn(Optional.empty());

        Block savedBlock = Block.builder()
                .id(100L)
                .blockerType(ProfileType.USER)
                .blockerId(1L)
                .blockedType(ProfileType.USER)
                .blockedId(targetUserId)
                .reason("Spam behavior")
                .build();
        when(blockRepository.save(any(Block.class))).thenReturn(savedBlock);

        relationshipIntegrityService.block(actorPrincipal, request);

        // Verify block saved
        verify(blockRepository).save(any(Block.class));
        // Verify both follows deleted in both directions
        verify(followRepository).deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 1L, TargetType.USER, targetUserId
        );
        verify(followRepository).deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, targetUserId, TargetType.USER, 1L
        );
    }

    @Test
    @DisplayName("Unblock user successfully removes active block record")
    void testUnblock_User_Success() {
        Long targetUserId = 2L;

        relationshipIntegrityService.unblock(actorPrincipal, targetUserId, ProfileType.USER);

        verify(blockRepository).deleteByBlockerTypeAndBlockerIdAndBlockedTypeAndBlockedId(
                ProfileType.USER, 1L, ProfileType.USER, targetUserId
        );
    }

    @Test
    @DisplayName("isBlocked checks bidirectional blocking status")
    void testIsBlocked_Bidirectional() {
        when(blockRepository.isBlockedBidirectional(ProfileType.USER, 1L, ProfileType.USER, 2L)).thenReturn(true);

        boolean blocked = relationshipIntegrityService.isBlocked(ProfileType.USER, 1L, ProfileType.USER, 2L);

        assertThat(blocked).isTrue();
        verify(blockRepository).isBlockedBidirectional(ProfileType.USER, 1L, ProfileType.USER, 2L);
    }

    @Test
    @DisplayName("getBlockedProfiles returns paginated details of blocked entities")
    void testGetBlockedProfiles_ReturnsPaginatedList() {
        Block block = Block.builder()
                .id(101L)
                .blockerType(ProfileType.USER)
                .blockerId(1L)
                .blockedType(ProfileType.USER)
                .blockedId(2L)
                .build();

        Page<Block> page = new PageImpl<>(List.of(block), PageRequest.of(0, 10), 1);
        when(blockRepository.findByBlockerTypeAndBlockerId(ProfileType.USER, 1L, PageRequest.of(0, 10))).thenReturn(page);

        User blockedUser = User.builder().id(2L).name("Bob Martin").build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(blockedUser));
        UserProfile profile = UserProfile.builder().headline("Software Engineer").build();
        when(userProfileRepository.findByUserId(2L)).thenReturn(Optional.of(profile));

        var response = relationshipIntegrityService.getBlockedProfiles(actorPrincipal, PageRequest.of(0, 10));

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        BlockedProfileResponse item = response.getContent().get(0);
        assertThat(item.getBlockedId()).isEqualTo(2L);
        assertThat(item.getName()).isEqualTo("Bob Martin");
        assertThat(item.getHeadline()).isEqualTo("Software Engineer");
    }

    @Test
    @DisplayName("Report profile creates ModerationReport safely with protected reporter privacy")
    void testReportProfile_Success() {
        ProfileReportRequest request = ProfileReportRequest.builder()
                .targetId(3L)
                .targetType("USER")
                .reason("SPAM")
                .details("Posting duplicate spam links")
                .build();

        User targetUser = User.builder().id(3L).name("Spam User").email("spam@user.com").build();
        when(userRepository.findById(3L)).thenReturn(Optional.of(targetUser));

        when(moderationReportRepository.save(any(ModerationReport.class))).thenAnswer(inv -> {
            ModerationReport r = inv.getArgument(0);
            r.setId(555L);
            return r;
        });

        relationshipIntegrityService.reportProfile(actorPrincipal, request, "127.0.0.1", "Mozilla/5.0");

        verify(moderationReportRepository).save(argThat(r ->
                "USER".equals(r.getTargetType()) &&
                Long.valueOf(3L).equals(r.getTargetId()) &&
                "user@test.com".equals(r.getReporter()) &&
                "SPAM".equals(r.getReason()) &&
                "Posting duplicate spam links".equals(r.getDetails()) &&
                "PENDING".equals(r.getStatus()) &&
                r.getReportCode() != null
        ));
    }
}
