package com.hyrrapp.modules.follow.domain;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.FollowRepository;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleIntegrationMatrixTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private FollowRepository followRepository;

    @Mock
    private com.hyrrapp.modules.user.repository.UserProfileRepository userProfileRepository;

    @InjectMocks
    private ProfileIdentityServiceImpl profileIdentityService;

    @Test
    @DisplayName("Matrix 1: Multiple roles (USER, RECRUITER, HIRING_MANAGER) on same account resolve to single canonical USER identity")
    void testMultipleRolesSameAccountResolveToSameCanonicalIdentity() {
        // User with RECRUITER role
        User recruiterUser = User.builder()
                .id(100L)
                .email("recruiter@example.com")
                .role(Role.RECRUITER)
                .active(true)
                .deleted(false)
                .build();
        UserPrincipal recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@example.com")
                .role(Role.RECRUITER)
                .build();

        // User with USER / CANDIDATE role
        User candidateUser = User.builder()
                .id(100L)
                .email("candidate@example.com")
                .role(Role.USER)
                .active(true)
                .deleted(false)
                .build();
        UserPrincipal candidatePrincipal = UserPrincipal.builder()
                .id(100L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(recruiterUser));
        ProfileIdentity identity1 = profileIdentityService.resolveActorIdentity(recruiterPrincipal, null);

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        ProfileIdentity identity2 = profileIdentityService.resolveActorIdentity(candidatePrincipal, null);

        assertThat(identity1).isEqualTo(identity2);
        assertThat(identity1.getType()).isEqualTo(ProfileType.USER);
        assertThat(identity1.getId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("Matrix 2: User cannot follow themselves even when accessed through different profiles or roles")
    void testSelfFollowPreventionAcrossRoles() {
        ProfileIdentity personalActor = ProfileIdentity.user(100L);
        ProfileIdentity personalTarget = ProfileIdentity.user(100L);

        assertThatThrownBy(() -> profileIdentityService.validateNotSelfFollow(personalActor, personalTarget))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Users cannot follow themselves");
    }

    @Test
    @DisplayName("Matrix 3: Numeric ID collision between User and Company does NOT cause identity confusion")
    void testNumericIdCollisionDistinctIdentities() {
        Long sharedId = 42L;
        ProfileIdentity userIdentity = ProfileIdentity.user(sharedId);
        ProfileIdentity companyIdentity = ProfileIdentity.company(sharedId);

        assertThat(userIdentity).isNotEqualTo(companyIdentity);
        assertThat(userIdentity.getType()).isEqualTo(ProfileType.USER);
        assertThat(companyIdentity.getType()).isEqualTo(ProfileType.COMPANY);
        assertThat(userIdentity.toString()).isEqualTo("USER:42");
        assertThat(companyIdentity.toString()).isEqualTo("COMPANY:42");

        // Self-follow check between USER:42 and COMPANY:42 must PASS because they are distinct entity types
        profileIdentityService.validateNotSelfFollow(userIdentity, companyIdentity);
    }

    @Test
    @DisplayName("Matrix 4: Company representation requires active membership with authorized role (OWNER, ADMIN, RECRUITER)")
    void testCompanyRepresentationAuthorization() {
        UserPrincipal principal = UserPrincipal.builder().id(50L).email("staff@company.com").build();
        Company company = Company.builder().id(500L).deleted(false).status("ACTIVE").build();

        when(companyRepository.findById(500L)).thenReturn(Optional.of(company));

        // Authorized as COMPANY_ADMIN
        CompanyMember adminMember = CompanyMember.builder()
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByUserIdAndCompanyId(50L, 500L)).thenReturn(Optional.of(adminMember));

        ProfileIdentity identity = profileIdentityService.resolveActorIdentity(principal, 500L);
        assertThat(identity).isEqualTo(ProfileIdentity.company(500L));

        // Unauthorized role (INTERVIEWER cannot act as company)
        CompanyMember interviewerMember = CompanyMember.builder()
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByUserIdAndCompanyId(50L, 500L)).thenReturn(Optional.of(interviewerMember));

        assertThatThrownBy(() -> profileIdentityService.resolveActorIdentity(principal, 500L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("does not permit acting on behalf of company");

        // Non-member rejected
        when(companyMemberRepository.findByUserIdAndCompanyId(50L, 500L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> profileIdentityService.resolveActorIdentity(principal, 500L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("is not a member of company");
    }

    @Test
    @DisplayName("Matrix 5: Following a company remains distinct from following its individual members or recruiters")
    void testCompanyFollowDistinctFromMemberFollow() {
        Long recruiterUserId = 300L;
        Long companyId = 500L;

        ProfileIdentity follower = ProfileIdentity.user(10L);
        ProfileIdentity targetRecruiter = ProfileIdentity.user(recruiterUserId);
        ProfileIdentity targetCompany = ProfileIdentity.company(companyId);

        assertThat(targetRecruiter).isNotEqualTo(targetCompany);
        assertThat(targetRecruiter.getType()).isEqualTo(ProfileType.USER);
        assertThat(targetCompany.getType()).isEqualTo(ProfileType.COMPANY);
    }
}
