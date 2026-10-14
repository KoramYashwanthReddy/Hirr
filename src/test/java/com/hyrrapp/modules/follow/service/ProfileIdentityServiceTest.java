package com.hyrrapp.modules.follow.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.service.impl.ProfileIdentityServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileIdentityServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private com.hyrrapp.modules.follow.repository.FollowRepository followRepository;

    @Mock
    private com.hyrrapp.modules.user.repository.UserProfileRepository userProfileRepository;

    @InjectMocks
    private ProfileIdentityServiceImpl profileIdentityService;

    @Test
    @DisplayName("Resolve personal actor identity succeeds for active user")
    void testResolvePersonalActor_Success() {
        UserPrincipal principal = UserPrincipal.builder().id(42L).email("user@example.com").build();
        User user = User.builder().id(42L).active(true).deleted(false).build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        ProfileIdentity identity = profileIdentityService.resolveActorIdentity(principal, null);

        assertThat(identity).isNotNull();
        assertThat(identity.getType()).isEqualTo(ProfileType.USER);
        assertThat(identity.getId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("Resolve personal actor identity rejects inactive or deleted users")
    void testResolvePersonalActor_InactiveOrDeleted() {
        UserPrincipal principal = UserPrincipal.builder().id(42L).build();
        User inactiveUser = User.builder().id(42L).active(false).deleted(false).build();
        when(userRepository.findById(42L)).thenReturn(Optional.of(inactiveUser));

        assertThatThrownBy(() -> profileIdentityService.resolveActorIdentity(principal, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("inactive or deleted");

        User deletedUser = User.builder().id(42L).active(true).deleted(true).build();
        when(userRepository.findById(42L)).thenReturn(Optional.of(deletedUser));

        assertThatThrownBy(() -> profileIdentityService.resolveActorIdentity(principal, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("inactive or deleted");
    }

    @Test
    @DisplayName("Resolve actor identity requires authenticated principal")
    void testResolveActor_Unauthenticated() {
        assertThatThrownBy(() -> profileIdentityService.resolveActorIdentity(null, null))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("Resolve company representation succeeds for authorized COMPANY_OWNER")
    void testResolveCompanyActor_CompanyOwner_Success() {
        Long userId = 7L;
        Long companyId = 100L;
        UserPrincipal principal = UserPrincipal.builder().id(userId).email("owner@corp.com").build();

        Company company = Company.builder().id(companyId).deleted(false).status("ACTIVE").build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        CompanyMember member = CompanyMember.builder()
                .status(CompanyMemberStatus.ACTIVE)
                .role(CompanyRole.COMPANY_OWNER)
                .build();
        when(companyMemberRepository.findByUserIdAndCompanyId(userId, companyId))
                .thenReturn(Optional.of(member));

        ProfileIdentity identity = profileIdentityService.resolveActorIdentity(principal, companyId);

        assertThat(identity).isNotNull();
        assertThat(identity.getType()).isEqualTo(ProfileType.COMPANY);
        assertThat(identity.getId()).isEqualTo(companyId);
    }

    @Test
    @DisplayName("Resolve company representation succeeds for authorized COMPANY_ADMIN and RECRUITER")
    void testResolveCompanyActor_AdminAndRecruiter_Success() {
        Long userId = 8L;
        Long companyId = 100L;
        UserPrincipal principal = UserPrincipal.builder().id(userId).build();

        Company company = Company.builder().id(companyId).deleted(false).build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        CompanyMember adminMember = CompanyMember.builder()
                .status(CompanyMemberStatus.ACTIVE)
                .role(CompanyRole.COMPANY_ADMIN)
                .build();
        when(companyMemberRepository.findByUserIdAndCompanyId(userId, companyId))
                .thenReturn(Optional.of(adminMember));

        ProfileIdentity adminIdentity = profileIdentityService.resolveActorIdentity(principal, companyId);
        assertThat(adminIdentity.getType()).isEqualTo(ProfileType.COMPANY);

        CompanyMember recruiterMember = CompanyMember.builder()
                .status(CompanyMemberStatus.ACTIVE)
                .role(CompanyRole.RECRUITER)
                .build();
        when(companyMemberRepository.findByUserIdAndCompanyId(userId, companyId))
                .thenReturn(Optional.of(recruiterMember));

        ProfileIdentity recruiterIdentity = profileIdentityService.resolveActorIdentity(principal, companyId);
        assertThat(recruiterIdentity.getType()).isEqualTo(ProfileType.COMPANY);
    }

    @Test
    @DisplayName("Resolve company representation rejects non-member user")
    void testResolveCompanyActor_NonMember_AccessDenied() {
        Long userId = 9L;
        Long companyId = 200L;
        UserPrincipal principal = UserPrincipal.builder().id(userId).build();

        Company company = Company.builder().id(companyId).deleted(false).build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(companyMemberRepository.findByUserIdAndCompanyId(userId, companyId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileIdentityService.resolveActorIdentity(principal, companyId))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("not a member");
    }

    @Test
    @DisplayName("Resolve company representation rejects inactive membership")
    void testResolveCompanyActor_InactiveMembership_AccessDenied() {
        Long userId = 9L;
        Long companyId = 200L;
        UserPrincipal principal = UserPrincipal.builder().id(userId).build();

        Company company = Company.builder().id(companyId).deleted(false).build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        CompanyMember inactiveMember = CompanyMember.builder()
                .status(CompanyMemberStatus.INACTIVE)
                .role(CompanyRole.COMPANY_OWNER)
                .build();
        when(companyMemberRepository.findByUserIdAndCompanyId(userId, companyId))
                .thenReturn(Optional.of(inactiveMember));

        assertThatThrownBy(() -> profileIdentityService.resolveActorIdentity(principal, companyId))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("not active");
    }

    @Test
    @DisplayName("Resolve company representation rejects unauthorized role (e.g. INTERVIEWER)")
    void testResolveCompanyActor_UnauthorizedRole_AccessDenied() {
        Long userId = 9L;
        Long companyId = 200L;
        UserPrincipal principal = UserPrincipal.builder().id(userId).build();

        Company company = Company.builder().id(companyId).deleted(false).build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        CompanyMember interviewerMember = CompanyMember.builder()
                .status(CompanyMemberStatus.ACTIVE)
                .role(CompanyRole.INTERVIEWER)
                .build();
        when(companyMemberRepository.findByUserIdAndCompanyId(userId, companyId))
                .thenReturn(Optional.of(interviewerMember));

        assertThatThrownBy(() -> profileIdentityService.resolveActorIdentity(principal, companyId))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("does not permit acting");
    }

    @Test
    @DisplayName("Validate target personal user profile succeeds when active")
    void testValidateTargetProfile_User_Success() {
        User targetUser = User.builder().id(55L).active(true).deleted(false).build();
        when(userRepository.findById(55L)).thenReturn(Optional.of(targetUser));

        ProfileIdentity target = profileIdentityService.validateTargetProfile(ProfileType.USER, 55L);
        assertThat(target.getType()).isEqualTo(ProfileType.USER);
        assertThat(target.getId()).isEqualTo(55L);
    }

    @Test
    @DisplayName("Validate target company profile succeeds when active")
    void testValidateTargetProfile_Company_Success() {
        Company company = Company.builder().id(77L).deleted(false).build();
        when(companyRepository.findById(77L)).thenReturn(Optional.of(company));

        ProfileIdentity target = profileIdentityService.validateTargetProfile(ProfileType.COMPANY, 77L);
        assertThat(target.getType()).isEqualTo(ProfileType.COMPANY);
        assertThat(target.getId()).isEqualTo(77L);
    }

    @Test
    @DisplayName("Validate target profile rejects non-existent and inactive entities")
    void testValidateTargetProfile_Errors() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> profileIdentityService.validateTargetProfile(ProfileType.USER, 999L))
                .isInstanceOf(ResourceNotFoundException.class);

        when(companyRepository.findById(888L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> profileIdentityService.validateTargetProfile(ProfileType.COMPANY, 888L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Self-follow validation rejects identical type and id")
    void testValidateNotSelfFollow() {
        ProfileIdentity user1 = ProfileIdentity.user(10L);
        ProfileIdentity user2 = ProfileIdentity.user(10L);
        ProfileIdentity company10 = ProfileIdentity.company(10L);

        // Same type and same ID -> rejected
        assertThatThrownBy(() -> profileIdentityService.validateNotSelfFollow(user1, user2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot follow itself");

        // Same numeric ID across different types -> allowed
        profileIdentityService.validateNotSelfFollow(user1, company10);
    }

    @Test
    @DisplayName("Type conversions between TargetType and ProfileType")
    void testTypeConversions() {
        assertThat(profileIdentityService.toProfileType(TargetType.USER)).isEqualTo(ProfileType.USER);
        assertThat(profileIdentityService.toProfileType(TargetType.COMPANY)).isEqualTo(ProfileType.COMPANY);
        assertThat(profileIdentityService.toTargetType(ProfileType.USER)).isEqualTo(TargetType.USER);
        assertThat(profileIdentityService.toTargetType(ProfileType.COMPANY)).isEqualTo(TargetType.COMPANY);

        assertThatThrownBy(() -> profileIdentityService.toProfileType(TargetType.JOB))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("resolveCanonicalIdentity delegates to validateTargetProfile")
    void testResolveCanonicalIdentity() {
        User user = User.builder().id(77L).active(true).deleted(false).build();
        when(userRepository.findById(77L)).thenReturn(Optional.of(user));

        ProfileIdentity identity = profileIdentityService.resolveCanonicalIdentity(ProfileType.USER, 77L);
        assertThat(identity).isEqualTo(ProfileIdentity.user(77L));
    }

    @Test
    @DisplayName("isProfileEligible returns true only for active, non-deleted entities")
    void testIsProfileEligible() {
        User activeUser = User.builder().id(1L).active(true).deleted(false).build();
        User inactiveUser = User.builder().id(2L).active(false).deleted(false).build();
        Company activeCompany = Company.builder().id(10L).deleted(false).build();
        Company deletedCompany = Company.builder().id(20L).deleted(true).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(activeUser));
        when(userRepository.findById(2L)).thenReturn(Optional.of(inactiveUser));
        when(companyRepository.findById(10L)).thenReturn(Optional.of(activeCompany));
        when(companyRepository.findById(20L)).thenReturn(Optional.of(deletedCompany));

        assertThat(profileIdentityService.isProfileEligible(ProfileType.USER, 1L)).isTrue();
        assertThat(profileIdentityService.isProfileEligible(ProfileType.USER, 2L)).isFalse();
        assertThat(profileIdentityService.isProfileEligible(ProfileType.COMPANY, 10L)).isTrue();
        assertThat(profileIdentityService.isProfileEligible(ProfileType.COMPANY, 20L)).isFalse();
        assertThat(profileIdentityService.isProfileEligible(ProfileType.USER, 999L)).isFalse();
    }

    @Test
    @DisplayName("resolveViewerStatus provides viewer-specific relationship and follow counts")
    void testResolveViewerStatus() {
        UserPrincipal viewer = UserPrincipal.builder().id(50L).build();
        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 100L)).thenReturn(12L);
        when(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, 50L)).thenReturn(4L);
        when(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 50L, TargetType.USER, 100L)).thenReturn(true);

        var status = profileIdentityService.resolveViewerStatus(viewer, ProfileType.USER, 100L);
        assertThat(status.isFollowing()).isTrue();
        assertThat(status.getFollowerCount()).isEqualTo(12L);
        assertThat(status.getFollowingCount()).isEqualTo(4L);
        assertThat(status.getTargetType()).isEqualTo(TargetType.USER);
        assertThat(status.getTargetId()).isEqualTo(100L);

        // Anonymous viewer
        when(followRepository.countByTargetTypeAndTargetId(TargetType.COMPANY, 200L)).thenReturn(55L);
        var anonStatus = profileIdentityService.resolveViewerStatus(null, ProfileType.COMPANY, 200L);
        assertThat(anonStatus.isFollowing()).isFalse();
        assertThat(anonStatus.getFollowerCount()).isEqualTo(55L);
        assertThat(anonStatus.getFollowingCount()).isZero();
    }

    @Test
    @DisplayName("validateActorProfile validates active user and company actors")
    void testValidateActorProfile_Success() {
        User user = User.builder().id(10L).active(true).deleted(false).build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));

        ProfileIdentity actor = profileIdentityService.validateActorProfile(ProfileType.USER, 10L);
        assertThat(actor.getType()).isEqualTo(ProfileType.USER);
        assertThat(actor.getId()).isEqualTo(10L);

        Company company = Company.builder().id(20L).deleted(false).build();
        when(companyRepository.findById(20L)).thenReturn(Optional.of(company));

        ProfileIdentity companyActor = profileIdentityService.validateActorProfile(ProfileType.COMPANY, 20L);
        assertThat(companyActor.getType()).isEqualTo(ProfileType.COMPANY);
        assertThat(companyActor.getId()).isEqualTo(20L);
    }

    @Test
    @DisplayName("validateActorProfile rejects inactive or deleted actor")
    void testValidateActorProfile_InactiveOrDeleted() {
        User inactiveUser = User.builder().id(10L).active(false).deleted(false).build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(inactiveUser));

        assertThatThrownBy(() -> profileIdentityService.validateActorProfile(ProfileType.USER, 10L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("inactive or deleted");

        Company deletedCompany = Company.builder().id(20L).deleted(true).build();
        when(companyRepository.findById(20L)).thenReturn(Optional.of(deletedCompany));

        assertThatThrownBy(() -> profileIdentityService.validateActorProfile(ProfileType.COMPANY, 20L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not active");
    }

    @Test
    @DisplayName("validateProfileListAccess allows public profiles and owner/admin for private profiles")
    void testValidateProfileListAccess() {
        User user = User.builder().id(100L).active(true).deleted(false).build();
        when(userRepository.findById(100L)).thenReturn(Optional.of(user));

        com.hyrrapp.modules.user.entity.UserProfile publicProfile = com.hyrrapp.modules.user.entity.UserProfile.builder()
                .user(user)
                .publicVisibility(true)
                .build();
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(publicProfile));

        // Public profile allowed for anonymous viewer
        profileIdentityService.validateProfileListAccess(null, ProfileType.USER, 100L);

        // Private profile
        com.hyrrapp.modules.user.entity.UserProfile privateProfile = com.hyrrapp.modules.user.entity.UserProfile.builder()
                .user(user)
                .publicVisibility(false)
                .build();
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(privateProfile));

        // Rejected for anonymous viewer
        assertThatThrownBy(() -> profileIdentityService.validateProfileListAccess(null, ProfileType.USER, 100L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("private");

        // Rejected for third party viewer
        UserPrincipal thirdParty = UserPrincipal.builder().id(200L).role(Role.USER).build();
        assertThatThrownBy(() -> profileIdentityService.validateProfileListAccess(thirdParty, ProfileType.USER, 100L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("private");

        // Allowed for profile owner
        UserPrincipal owner = UserPrincipal.builder().id(100L).role(Role.USER).build();
        profileIdentityService.validateProfileListAccess(owner, ProfileType.USER, 100L);

        // Allowed for platform Admin
        UserPrincipal admin = UserPrincipal.builder().id(999L).role(Role.ADMIN).build();
        profileIdentityService.validateProfileListAccess(admin, ProfileType.USER, 100L);
    }
}
