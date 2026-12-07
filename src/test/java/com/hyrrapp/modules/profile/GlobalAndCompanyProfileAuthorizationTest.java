package com.hyrrapp.modules.profile;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.TeamMemberResponse;
import com.hyrrapp.modules.company.dto.UpdateMemberRoleRequest;
import com.hyrrapp.modules.company.dto.UpdateMemberWorkProfileAdminRequest;
import com.hyrrapp.modules.company.dto.UpdateMyCompanyWorkProfileRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.security.CompanySecurityEvaluator;
import com.hyrrapp.modules.company.service.CompanyActivityLogService;
import com.hyrrapp.modules.company.service.impl.CompanyActivityLogServiceImpl;
import com.hyrrapp.modules.company.service.impl.CompanyTeamServiceImpl;
import com.hyrrapp.modules.company.service.impl.CompanyWorkProfileServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.security.ProfileSecurityEvaluator;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import com.hyrrapp.modules.user.service.ProfilePrivacyService;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 17: Global and Company-Scoped Role-Based Access Control and Profile Authorization Tests")
public class GlobalAndCompanyProfileAuthorizationTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private ProfilePrivacyService profilePrivacyService;
    @Mock
    private ProfileDocumentStorageService documentStorageService;
    @Mock
    private CompanyActivityLogService activityLogService;
    @Mock
    private JobPostingRepository jobPostingRepository;

    private CompanySecurityEvaluator companySecurityEvaluator;
    private ProfileSecurityEvaluator profileSecurityEvaluator;
    private CompanyTeamServiceImpl companyTeamService;
    private CompanyWorkProfileServiceImpl companyWorkProfileService;
    private CompanyActivityLogServiceImpl companyActivityLogService;
    private ProfileServiceImpl profileService;
    private com.hyrrapp.modules.application.repository.JobApplicationRepository documentApplications;

    private User aliceUser;
    private User bobUser;
    private User charlieUser;
    private User adminUser;

    private Company companyA;
    private Company companyB;

    private CompanyMember aliceMemberInCompanyA;
    private CompanyMember bobMemberInCompanyA;
    private CompanyMember charlieMemberInCompanyB;

    @BeforeEach
    void setUp() {
        companySecurityEvaluator = new CompanySecurityEvaluator(userRepository, companyRepository, companyMemberRepository);
        profileSecurityEvaluator = new ProfileSecurityEvaluator(userRepository, userDocumentRepository, companyMemberRepository, profilePrivacyService);

        companyTeamService = new CompanyTeamServiceImpl(
                companyMemberRepository, null, companyRepository, userRepository,
                null, null, jobPostingRepository, null, activityLogService, null
        );

        companyWorkProfileService = new CompanyWorkProfileServiceImpl(
                companyMemberRepository, null, userProfileRepository, activityLogService
        );

        companyActivityLogService = new CompanyActivityLogServiceImpl(
                null, companyRepository, companyMemberRepository
        );

        profileService = new ProfileServiceImpl(
                userRepository, userProfileRepository, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, userDocumentRepository, null, null,
                documentStorageService, null, null
        );
        ReflectionTestUtils.setField(profileService, "companyMemberRepository", companyMemberRepository);
        ReflectionTestUtils.setField(profileService, "profilePrivacyService", profilePrivacyService);
        documentApplications = mock(com.hyrrapp.modules.application.repository.JobApplicationRepository.class);
        var documentRecruitment = mock(com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization.class);
        ReflectionTestUtils.setField(profileService, "documentAccessPolicy",
                new com.hyrrapp.modules.user.security.ProfileDocumentAccessPolicy(documentApplications, documentRecruitment, profilePrivacyService));
        ReflectionTestUtils.setField(profileSecurityEvaluator, "documentAccessPolicy",
                new com.hyrrapp.modules.user.security.ProfileDocumentAccessPolicy(documentApplications, documentRecruitment, profilePrivacyService));

        // Setup Entities
        aliceUser = User.builder()
                .id(1L)
                .email("alice@hirrapp.com")
                .name("Alice Owner")
                .role(Role.USER) // Global role is ordinary USER
                .active(true)
                .build();

        bobUser = User.builder()
                .id(2L)
                .email("bob@hirrapp.com")
                .name("Bob Member")
                .role(Role.USER)
                .active(true)
                .build();

        charlieUser = User.builder()
                .id(3L)
                .email("charlie@hirrapp.com")
                .name("Charlie Suspended")
                .role(Role.USER)
                .active(true)
                .build();

        adminUser = User.builder()
                .id(99L)
                .email("superadmin@hirrapp.com")
                .name("Super Administrator")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();

        companyA = Company.builder()
                .id(100L)
                .name("Acme Corp")
                .status("APPROVED")
                .deleted(false)
                .build();

        companyB = Company.builder()
                .id(200L)
                .name("Beta Solutions")
                .status("APPROVED")
                .deleted(false)
                .build();

        // Alice is COMPANY_OWNER in Company A
        aliceMemberInCompanyA = CompanyMember.builder()
                .id(1001L)
                .company(companyA)
                .user(aliceUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        // Bob is RECRUITER in Company A
        bobMemberInCompanyA = CompanyMember.builder()
                .id(1002L)
                .company(companyA)
                .user(bobUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        // Charlie is SUSPENDED in Company B
        charlieMemberInCompanyB = CompanyMember.builder()
                .id(2001L)
                .company(companyB)
                .user(charlieUser)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.SUSPENDED)
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        lenient().when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    // =========================================================================
    // 1. GLOBAL VS COMPANY-SCOPED ROLES & COMPANY ISOLATION
    // =========================================================================

    @Test
    @DisplayName("1.1 Company owner in Company A cannot access Company B dashboard or members (Cross-Company Isolation)")
    void companyOwnerInCompanyA_cannotAccessCompanyB() {
        authenticateAs(aliceUser);

        when(companyMemberRepository.findByUserIdAndCompanyId(aliceUser.getId(), 200L))
                .thenReturn(Optional.empty());

        // Alice tries to get team members of Company B
        assertThrows(AccessDeniedException.class, () ->
                companyTeamService.getTeamMembers(200L, aliceUser));

        // Alice tries to get dashboard of Company B
        assertThrows(AccessDeniedException.class, () ->
                companyTeamService.getCompanyDashboardStats(200L, aliceUser));
    }

    @Test
    @DisplayName("1.2 CompanySecurityEvaluator resolves roles strictly within requested company boundary")
    void companySecurityEvaluator_enforcesCompanyBoundary() {
        authenticateAs(aliceUser);

        when(companyMemberRepository.findByCompanyIdAndUserId(100L, aliceUser.getId()))
                .thenReturn(Optional.of(aliceMemberInCompanyA));
        when(companyMemberRepository.findByCompanyIdAndUserId(200L, aliceUser.getId()))
                .thenReturn(Optional.empty());

        // Alice is owner in Company 100
        assertTrue(companySecurityEvaluator.hasActiveMembership(100L));
        assertTrue(companySecurityEvaluator.isCompanyOwner(100L));
        assertTrue(companySecurityEvaluator.hasCompanyRole(100L, "COMPANY_OWNER"));

        // Alice is NOT owner or member in Company 200
        assertFalse(companySecurityEvaluator.hasActiveMembership(200L));
        assertFalse(companySecurityEvaluator.isCompanyOwner(200L));
        assertFalse(companySecurityEvaluator.hasCompanyRole(200L, "COMPANY_OWNER"));

        // Assertion throws for Company 200
        assertThrows(AccessDeniedException.class, () ->
                companySecurityEvaluator.enforceCompanyRole(200L, CompanyRole.COMPANY_OWNER));
    }

    @Test
    @DisplayName("1.3 Platform Super Admin bypasses company-scoped restrictions for administrative governance")
    void platformSuperAdmin_bypassesCompanyBoundary() {
        authenticateAs(adminUser);

        assertTrue(companySecurityEvaluator.hasActiveMembership(100L));
        assertTrue(companySecurityEvaluator.isCompanyOwner(100L));
        assertTrue(companySecurityEvaluator.hasCompanyRole(100L, "COMPANY_ADMIN"));
        assertTrue(companySecurityEvaluator.hasActiveMembership(200L));
    }

    // =========================================================================
    // 2. INACTIVE AND SUSPENDED MEMBERSHIP REJECTION
    // =========================================================================

    @Test
    @DisplayName("2.1 Suspended member cannot access company dashboard or team")
    void suspendedMember_cannotAccessCompanyDashboardOrTeam() {
        authenticateAs(charlieUser);

        // Charlie's membership in Company B is SUSPENDED
        when(companyMemberRepository.findByUserIdAndCompanyId(charlieUser.getId(), 200L))
                .thenReturn(Optional.of(charlieMemberInCompanyB));

        assertThrows(AccessDeniedException.class, () ->
                companyTeamService.getTeamMembers(200L, charlieUser));

        assertThrows(AccessDeniedException.class, () ->
                companyTeamService.getCompanyDashboardStats(200L, charlieUser));
    }

    @Test
    @DisplayName("2.2 Suspended member cannot view or update work profile")
    void suspendedMember_cannotAccessWorkProfile() {
        when(companyMemberRepository.findByUserIdAndCompanyId(charlieUser.getId(), 200L))
                .thenReturn(Optional.of(charlieMemberInCompanyB));

        assertThrows(AccessDeniedException.class, () ->
                companyWorkProfileService.getMyWorkProfile(200L, charlieUser));

        UpdateMyCompanyWorkProfileRequest req = new UpdateMyCompanyWorkProfileRequest();
        req.setTitle("Attempted Update");

        assertThrows(AccessDeniedException.class, () ->
                companyWorkProfileService.updateMyWorkProfile(200L, req, charlieUser));
    }

    @Test
    @DisplayName("2.3 CompanyActivityLogService rejects non-members and does NOT auto-create company ownership")
    void activityLogService_rejectsNonMembers_withoutAutoCreatingOwnership() {
        authenticateAs(bobUser);

        when(companyMemberRepository.findByUserIdAndCompanyId(bobUser.getId(), 200L))
                .thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () ->
                companyActivityLogService.getActivityLogs(200L, 0, 50, bobUser));

        // Verify that NO new company member was saved
        verify(companyMemberRepository, never()).save(any(CompanyMember.class));
    }

    // =========================================================================
    // 3. ROLE ESCALATION & SELF-MODIFICATION GUARDS
    // =========================================================================

    @Test
    @DisplayName("3.1 Company member cannot escalate or change their own role")
    void memberCannotChangeOwnRole() {
        authenticateAs(aliceUser);

        // Alice is owner of Company A
        when(companyMemberRepository.findByUserIdAndCompanyId(aliceUser.getId(), 100L))
                .thenReturn(Optional.of(aliceMemberInCompanyA));
        when(companyMemberRepository.findById(1001L))
                .thenReturn(Optional.of(aliceMemberInCompanyA));

        UpdateMemberRoleRequest request = new UpdateMemberRoleRequest();
        request.setRole(CompanyRole.COMPANY_ADMIN);

        // Attempting to change own role
        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                companyTeamService.updateMemberRole(100L, 1001L, request, aliceUser));

        assertThat(ex.getMessage()).contains("cannot modify your own membership role");
    }

    @Test
    @DisplayName("3.2 Company Admin cannot self-escalate or change role through work profile updates")
    void adminCannotSelfEscalateViaWorkProfileUpdate() {
        authenticateAs(aliceUser);

        when(companyMemberRepository.findByUserIdAndCompanyId(aliceUser.getId(), 100L))
                .thenReturn(Optional.of(aliceMemberInCompanyA));
        when(companyMemberRepository.findById(1001L))
                .thenReturn(Optional.of(aliceMemberInCompanyA));

        UpdateMemberWorkProfileAdminRequest req = new UpdateMemberWorkProfileAdminRequest();
        req.setRole(CompanyRole.RECRUITER);

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                companyWorkProfileService.updateMemberWorkProfileByAdmin(100L, 1001L, req, aliceUser));

        assertThat(ex.getMessage()).contains("cannot modify your own company role");
    }

    @Test
    @DisplayName("3.3 Company Admin cannot remove themselves through the team management console")
    void memberCannotRemoveThemselvesThroughTeamManagement() {
        authenticateAs(aliceUser);

        when(companyMemberRepository.findByUserIdAndCompanyId(aliceUser.getId(), 100L))
                .thenReturn(Optional.of(aliceMemberInCompanyA));
        when(companyMemberRepository.findById(1001L))
                .thenReturn(Optional.of(aliceMemberInCompanyA));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                companyTeamService.removeMember(100L, 1001L, aliceUser));

        assertThat(ex.getMessage()).contains("cannot remove yourself");
    }

    @Test
    @DisplayName("3.4 Ordinary Recruiter cannot perform company-administrative operations")
    void recruiterCannotPerformAdministrativeOperations() {
        authenticateAs(bobUser);

        when(companyMemberRepository.findByUserIdAndCompanyId(bobUser.getId(), 100L))
                .thenReturn(Optional.of(bobMemberInCompanyA));

        UpdateMemberRoleRequest request = new UpdateMemberRoleRequest();
        request.setRole(CompanyRole.HIRING_MANAGER);

        assertThrows(AccessDeniedException.class, () ->
                companyTeamService.updateMemberRole(100L, 1002L, request, bobUser));

        assertThrows(AccessDeniedException.class, () ->
                companyTeamService.removeMember(100L, 1002L, bobUser));
    }

    // =========================================================================
    // 4. PERSONAL PROFILE AUTHORIZATION & IDOR PREVENTION
    // =========================================================================

    @Test
    @DisplayName("4.1 ProfileSecurityEvaluator enforces personal profile ownership")
    void profileSecurityEvaluator_enforcesOwnership() {
        authenticateAs(aliceUser);

        assertTrue(profileSecurityEvaluator.isSelf(1L));
        assertFalse(profileSecurityEvaluator.isSelf(2L));

        assertThrows(AccessDeniedException.class, () ->
                profileSecurityEvaluator.enforceOwner(2L));
    }

    @Test
    @DisplayName("4.2 User cannot delete or modify another user's profile document")
    void userCannotDeleteAnotherUsersDocument() {
        authenticateAs(aliceUser);

        UserDocument bobDoc = UserDocument.builder()
                .id(501L)
                .user(bobUser)
                .storageReference("docs/bob_resume.pdf")
                .originalFilename("bob_resume.pdf")
                .build();

        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(bobDoc));

        assertThrows(AccessDeniedException.class, () ->
                profileService.deleteDocument(aliceUser.getEmail(), 501L));

        assertThrows(AccessDeniedException.class, () ->
                profileService.setPrimaryResume(aliceUser.getEmail(), 501L));
    }

    @Test
    @DisplayName("4.3 Recruiter cannot download candidate resume if candidate has showResumes set to false")
    void recruiterCannotDownloadResume_whenPrivacyRestricted() {
        authenticateAs(bobUser);

        UserDocument aliceDoc = UserDocument.builder()
                .id(701L)
                .user(aliceUser)
                .storageReference("docs/alice_resume.pdf")
                .originalFilename("alice_resume.pdf")
                .build();

        UserProfilePrivacy privatePrivacy = UserProfilePrivacy.builder()
                .user(aliceUser)
                .showResumes(false)
                .build();

        when(userDocumentRepository.findById(701L)).thenReturn(Optional.of(aliceDoc));
        when(profilePrivacyService.getOrCreatePrivacy(aliceUser)).thenReturn(privatePrivacy);

        assertThrows(AccessDeniedException.class, () ->
                profileService.downloadDocument(bobUser.getEmail(), 701L));
    }

    @Test
    @DisplayName("4.4 Verified Recruiter can download candidate resume when candidate has showResumes set to true")
    void recruiterCanDownloadResume_whenAuthorizedAndPermitted() {
        authenticateAs(bobUser);

        UserDocument aliceDoc = UserDocument.builder()
                .id(701L)
                .user(aliceUser)
                .storageReference("docs/alice_resume.pdf")
                .originalFilename("alice_resume.pdf")
                .build();

        UserProfilePrivacy publicPrivacy = UserProfilePrivacy.builder()
                .user(aliceUser)
                .showResumes(true)
                .build();

        byte[] fakeBytes = "PDF-SAMPLE-CONTENT".getBytes();

        when(userDocumentRepository.findById(701L)).thenReturn(Optional.of(aliceDoc));
        when(profilePrivacyService.getOrCreatePrivacy(aliceUser)).thenReturn(publicPrivacy);
        when(documentApplications.findByUserIdAndResumeDocumentId(aliceUser.getId(), 701L)).thenReturn(List.of(
                com.hyrrapp.modules.application.entity.JobApplication.builder()
                        .id(702L).user(aliceUser).companyId(bobMemberInCompanyA.getCompanyId())
                        .resumeDocumentId(701L).build()));
        when(documentStorageService.retrieveDocument("docs/alice_resume.pdf")).thenReturn(fakeBytes);

        byte[] downloaded = profileService.downloadDocument(bobUser.getEmail(), 701L);
        assertThat(downloaded).isEqualTo(fakeBytes);
    }
}
