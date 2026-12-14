package com.hyrrapp.modules.profile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.*;
import com.hyrrapp.modules.search.repository.UserSearchHistoryRepository;
import com.hyrrapp.modules.search.service.impl.CandidateSearchServiceImpl;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.user.dto.ChangePasswordRequest;
import com.hyrrapp.modules.user.dto.lifecycle.CreateDeletionRequest;
import com.hyrrapp.modules.user.dto.lifecycle.UpdateConsentRequest;
import com.hyrrapp.modules.user.dto.privacy.UpdateProfilePrivacyRequest;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import com.hyrrapp.modules.user.service.impl.ProfilePrivacyServiceImpl;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import com.hyrrapp.modules.user.service.impl.UserDataLifecycleServiceImpl;
import com.hyrrapp.modules.user.service.impl.UserServiceImpl;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 19: Profile Security, Sensitive Data Protection, Audit Logging and Privacy Enforcement")
public class ProfileSecurityPrivacyAndAuditTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileJsonStore userProfileRepository;
    @Mock
    private UserProfilePrivacyRepository privacyRepository;
    @Mock
    private UserExperienceRepository experienceRepository;
    @Mock
    private UserEducationRepository educationRepository;
    @Mock
    private UserCertificationRepository certificationRepository;
    @Mock
    private UserProjectRepository projectRepository;
    @Mock
    private UserSkillRepository skillRepository;
    @Mock
    private SkillRepository globalSkillRepository;
    @Mock
    private UserVolunteerRepository volunteerRepository;
    @Mock
    private UserHonorRepository honorRepository;
    @Mock
    private UserPublicationRepository publicationRepository;
    @Mock
    private UserPatentRepository patentRepository;
    @Mock
    private UserTestScoreRepository testScoreRepository;
    @Mock
    private UserCourseRepository courseRepository;
    @Mock
    private UserOrganizationRepository organizationRepository;
    @Mock
    private UserCauseRepository causeRepository;
    @Mock
    private UserCareerBreakRepository careerBreakRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private UserJobPreferencesJsonStore jobPreferenceRepository;
    @Mock
    private UserCareerGoalsJsonStore careerGoalRepository;
    @Mock
    private ProfileDocumentStorageService documentStorageService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ProfileIdentityService profileIdentityService;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private SuperAdminAuditLogService auditLogService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private EntityManager entityManager;

    // Search mocks
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private com.hyrrapp.modules.superadmin.repository.CompanyRepository companyRepository;
    @Mock
    private UserSearchHistoryRepository searchHistoryRepository;

    // Lifecycle mocks
    @Mock
    private UserConsentRepository userConsentRepository;
    @Mock
    private UserConsentHistoryRepository userConsentHistoryRepository;
    @Mock
    private UserDataExportRequestRepository dataExportRequestRepository;
    @Mock
    private UserDeletionRequestRepository deletionRequestRepository;
    @Mock
    private UserCorrectionRequestRepository correctionRequestRepository;
    @Mock
    private TokenBlacklistService tokenBlacklistService;
    @Mock
    private HttpServletRequest servletRequest;

    private ProfileServiceImpl profileService;
    private com.hyrrapp.modules.application.repository.JobApplicationRepository documentApplications;
    private ProfilePrivacyServiceImpl privacyService;
    private CandidateSearchServiceImpl candidateSearchService;
    private UserServiceImpl userService;
    private UserDataLifecycleServiceImpl lifecycleService;

    private User owner;
    private User viewerUser;
    private User recruiterUser;
    private User adminUser;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal viewerPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal adminPrincipal;

    private UserProfile ownerProfile;
    private UserProfilePrivacy ownerPrivacy;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(101L);
        owner.setEmail("candidate@hirrapp.com");
        owner.setName("Alex Morgan");
        owner.setRole(Role.USER);

        viewerUser = new User();
        viewerUser.setId(202L);
        viewerUser.setEmail("viewer@hirrapp.com");
        viewerUser.setName("Alice Viewer");
        viewerUser.setRole(Role.USER);

        recruiterUser = new User();
        recruiterUser.setId(303L);
        recruiterUser.setEmail("recruiter@hirecorp.com");
        recruiterUser.setName("Sam Recruiter");
        recruiterUser.setRole(Role.RECRUITER);

        adminUser = new User();
        adminUser.setId(999L);
        adminUser.setEmail("admin@hirrapp.com");
        adminUser.setName("System Admin");
        adminUser.setRole(Role.ADMIN);

        ownerPrincipal = UserPrincipal.builder()
                .id(owner.getId())
                .email(owner.getEmail())
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        viewerPrincipal = UserPrincipal.builder()
                .id(viewerUser.getId())
                .email(viewerUser.getEmail())
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(recruiterUser.getId())
                .email(recruiterUser.getEmail())
                .role(Role.RECRUITER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(adminUser.getId())
                .email(adminUser.getEmail())
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        ownerProfile = UserProfile.builder()
                .id(1L)
                .user(owner)
                .firstName("Alex")
                .lastName("Morgan")
                .phone("+1-555-0199")
                .headline("Staff Software Engineer")
                .city("San Francisco")
                .country("United States")
                .aboutSummary("Seasoned distributed systems architect.")
                .publicVisibility(true)
                .build();

        ownerPrivacy = UserProfilePrivacy.builder()
                .id(1L)
                .user(owner)
                .visibilityMode(ProfileVisibilityMode.PUBLIC)
                .showEmail(true)
                .showPhone(true)
                .showAddress(true)
                .showHeadline(true)
                .showSummary(true)
                .showExperience(true)
                .showEducation(true)
                .showSkills(true)
                .showProjects(true)
                .showCertifications(true)
                .showResumes(true)
                .showJobPreferences(true)
                .recruiterSignal(true)
                .shareUpdates(true)
                .build();

        privacyService = new ProfilePrivacyServiceImpl(
                privacyRepository,
                userProfileRepository,
                userRepository,
                cacheInvalidationService
        );
        ReflectionTestUtils.setField(privacyService, "auditLogService", auditLogService);

        profileService = new ProfileServiceImpl(
                userRepository,
                userProfileRepository,
                educationRepository,
                experienceRepository,
                certificationRepository,
                projectRepository,
                skillRepository,
                globalSkillRepository,
                volunteerRepository,
                honorRepository,
                publicationRepository,
                patentRepository,
                testScoreRepository,
                courseRepository,
                organizationRepository,
                causeRepository,
                careerBreakRepository,
                userDocumentRepository,
                jobPreferenceRepository,
                careerGoalRepository,
                documentStorageService,
                notificationService,
                profileIdentityService
        );
        ReflectionTestUtils.setField(profileService, "profilePrivacyService", privacyService);
        documentApplications = mock(com.hyrrapp.modules.application.repository.JobApplicationRepository.class);
        var documentRecruitment = mock(com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization.class);
        lenient().doAnswer(invocation -> {
            if (!recruiterUser.getEmail().equals(invocation.getArgument(1))) {
                throw new AccessDeniedException("Recruitment membership required");
            }
            return null;
        }).when(documentRecruitment).authorizeApplication(any(), any(), any());
        ReflectionTestUtils.setField(profileService, "documentAccessPolicy",
                new com.hyrrapp.modules.user.security.ProfileDocumentAccessPolicy(documentApplications, documentRecruitment, privacyService));
        ReflectionTestUtils.setField(profileService, "companyMemberRepository", companyMemberRepository);
        ReflectionTestUtils.setField(profileService, "auditLogService", auditLogService);

        candidateSearchService = new CandidateSearchServiceImpl(
                jobPostingRepository,
                companyRepository,
                userRepository,
                userProfileRepository,
                globalSkillRepository,
                searchHistoryRepository
        );
        ReflectionTestUtils.setField(candidateSearchService, "userProfilePrivacyRepository", privacyRepository);

        userService = new UserServiceImpl(userRepository, passwordEncoder, entityManager);
        ReflectionTestUtils.setField(userService, "auditLogService", auditLogService);

        lifecycleService = new UserDataLifecycleServiceImpl(
                userRepository,
                userConsentRepository,
                userConsentHistoryRepository,
                dataExportRequestRepository,
                deletionRequestRepository,
                correctionRequestRepository,
                companyMemberRepository,
                userProfileRepository,
                privacyRepository,
                experienceRepository,
                educationRepository,
                skillRepository,
                projectRepository,
                certificationRepository,
                honorRepository,
                causeRepository,
                userDocumentRepository,
                jobPreferenceRepository,
                passwordEncoder,
                tokenBlacklistService
        );
        ReflectionTestUtils.setField(lifecycleService, "auditLogService", auditLogService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ========================================================
    // 1. Candidate Search PII Leakage Protection
    // ========================================================

    @Test
    @DisplayName("Candidate Search: Prevents email leakage when candidate has no name and showEmail is false")
    void testCandidateSearchDoesNotLeakEmailWhenNameMissingAndShowEmailFalse() {
        User namelessUser = new User();
        namelessUser.setId(505L);
        namelessUser.setEmail("confidential.candidate@example.com");
        namelessUser.setName(null);

        UserProfile namelessProfile = UserProfile.builder()
                .id(5L)
                .user(namelessUser)
                .firstName(null)
                .lastName(null)
                .headline("Cloud Security Architect")
                .city("Seattle")
                .country("United States")
                .build();

        UserProfilePrivacy namelessPrivacy = UserProfilePrivacy.builder()
                .id(5L)
                .user(namelessUser)
                .visibilityMode(ProfileVisibilityMode.PUBLIC)
                .showEmail(false)
                .showHeadline(false)
                .showAddress(false)
                .build();

        when(userRepository.searchNonDeletedUsers(any(), any()))
                .thenReturn(new PageImpl<>(List.of(namelessUser), PageRequest.of(0, 10), 1));
        when(userProfileRepository.findByUserIdIn(List.of(namelessUser.getId()))).thenReturn(List.of(namelessProfile));
        when(privacyRepository.findByUserIdIn(List.of(namelessUser.getId()))).thenReturn(List.of(namelessPrivacy));

        CandidateSearchResponse searchResponse = candidateSearchService.search(
                "security", "PEOPLE", 0, 10, null, null, null, null, null, null, null, null, null
        );

        CategorySearchResult result = searchResponse.getCategories().get("people");
        assertThat(result).isNotNull();
        assertThat(result.getItems()).hasSize(1);
        PeopleSearchResultDto dto = (PeopleSearchResultDto) result.getItems().get(0);

        // Verification of critical PII protection
        assertThat(dto.getName()).isEqualTo("HirrApp Candidate");
        assertThat(dto.getName()).doesNotContain("confidential.candidate@example.com");
        assertThat(dto.getHeadline()).isEqualTo("Professional Specialist");
        assertThat(dto.getLocation()).isEqualTo("Location Private");
    }

    // ========================================================
    // 2. Profile Access & Administrative Audit Logging
    // ========================================================

    @Test
    @DisplayName("Admin: Viewing candidate profile records ADMIN_PROFILE_ACCESSED audit event")
    void testAdminViewingCandidateProfileRecordsAuditEvent() {
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(userProfileRepository.findByUserId(owner.getId())).thenReturn(Optional.of(ownerProfile));
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(ownerPrivacy));
        when(profileIdentityService.resolveViewerStatus(any(), any(), any()))
                .thenReturn(com.hyrrapp.modules.follow.dto.FollowStatusResponse.builder().isFollowing(false).build());

        FullProfileResponse response = profileService.getFullProfileByUserId(owner.getId(), adminPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getEmail()).isEqualTo("candidate@hirrapp.com");

        verify(auditLogService, times(1)).logAction(
                eq(adminPrincipal.getId()),
                eq(adminPrincipal.getEmail()),
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq("ADMIN_PROFILE_ACCESSED"),
                contains("Administrator accessed profile")
        );
    }

    // ========================================================
    // 3. Document Access Control & Download Auditing
    // ========================================================

    @Test
    @DisplayName("Document Access: Owner, authorized recruiter, and admin permissions with audit log")
    void testDocumentAccessControlsAndAuditing() {
        UserDocument doc = new UserDocument();
        doc.setId(10L);
        doc.setUser(owner);
        doc.setStorageReference("users/101/Alex_Resume.pdf");
        doc.setOriginalFilename("Alex_Resume.pdf");
        doc.setMimeType("application/pdf");
        doc.setCategory("RESUME");
        doc.setActive(true);

        var application = com.hyrrapp.modules.application.entity.JobApplication.builder()
                .id(11L).user(owner).companyId(50L).resumeDocumentId(10L).build();
        when(documentApplications.findByUserIdAndResumeDocumentId(owner.getId(), 10L)).thenReturn(List.of(application));

        when(userDocumentRepository.findById(10L)).thenReturn(Optional.of(doc));
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(ownerPrivacy));
        when(documentStorageService.retrieveDocument("users/101/Alex_Resume.pdf"))
                .thenReturn("sample-pdf-bytes".getBytes(StandardCharsets.UTF_8));
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(userRepository.findByEmail(recruiterUser.getEmail())).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findByEmail(viewerUser.getEmail())).thenReturn(Optional.of(viewerUser));

        // 1. Owner can download and event is audited
        byte[] ownerDownload = profileService.downloadDocument(owner.getEmail(), 10L);
        assertThat(ownerDownload).isNotEmpty();

        verify(auditLogService, times(1)).logAction(
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq("PROFILE_DOCUMENT_DOWNLOADED"),
                contains("downloaded by candidate@hirrapp.com")
        );

        // 2. Third-party regular viewer is denied
        assertThrows(AccessDeniedException.class, () ->
                profileService.downloadDocument(viewerUser.getEmail(), 10L)
        );

        // 3. Recruiter denied when candidate has showResumes = false
        ownerPrivacy.setShowResumes(false);
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(ownerPrivacy));

        assertThrows(AccessDeniedException.class, () ->
                profileService.downloadDocument(recruiterUser.getEmail(), 10L)
        );

        // 4. Recruiter allowed when candidate has showResumes = true
        ownerPrivacy.setShowResumes(true);
        byte[] recruiterDownload = profileService.downloadDocument(recruiterUser.getEmail(), 10L);
        assertThat(recruiterDownload).isNotEmpty();
    }

    // ========================================================
    // 4. Privacy Settings & Section-Level Filtering
    // ========================================================

    @Test
    @DisplayName("Privacy Settings Update: Audits PROFILE_PRIVACY_UPDATED event")
    void testPrivacySettingsUpdateAudited() {
        UpdateProfilePrivacyRequest request = new UpdateProfilePrivacyRequest();
        request.setVisibilityMode(ProfileVisibilityMode.AUTHENTICATED);
        request.setShowEmail(false);
        request.setShowPhone(false);

        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(ownerPrivacy));
        when(privacyRepository.save(any(UserProfilePrivacy.class))).thenAnswer(i -> i.getArgument(0));

        privacyService.updatePrivacySettings(owner.getEmail(), request);

        verify(auditLogService, times(1)).logAction(
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq("PROFILE_PRIVACY_UPDATED"),
                contains("Personal profile visibility set to")
        );
    }

    @Test
    @DisplayName("Section-Level Privacy: Conceals contact details when showEmail, showPhone, showAddress are false")
    void testSectionLevelPrivacyConcealsContactDetails() {
        ownerPrivacy.setShowEmail(false);
        ownerPrivacy.setShowPhone(false);
        ownerPrivacy.setShowAddress(false);

        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(ownerPrivacy));

        FullProfileResponse fullResponse = FullProfileResponse.builder()
                .userId(owner.getId())
                .email(owner.getEmail())
                .phone(ownerProfile.getPhone())
                .city(ownerProfile.getCity())
                .country(ownerProfile.getCountry())
                .headline(ownerProfile.getHeadline())
                .build();

        FullProfileResponse filtered = privacyService.filterProfileResponse(fullResponse, owner, viewerPrincipal);

        assertThat(filtered.getEmail()).isNull();
        assertThat(filtered.getPhone()).isNull();
        assertThat(filtered.getCity()).isNull();
        assertThat(filtered.getCountry()).isEqualTo("United States");
        assertThat(filtered.getHeadline()).isEqualTo("Staff Software Engineer");
    }

    // ========================================================
    // 5. Account Security & Data Lifecycle Auditing
    // ========================================================

    @Test
    @DisplayName("Account Security: Password change produces PASSWORD_CHANGED audit event")
    void testPasswordChangeAudited() {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword("OldPass123!");
        request.setNewPassword("NewPass456!");

        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(userRepository.findByIdForUpdate(owner.getId())).thenReturn(Optional.of(owner));
        owner.setPassword("encodedOldPass");
        when(passwordEncoder.matches("OldPass123!", "encodedOldPass")).thenReturn(true);
        when(passwordEncoder.matches("NewPass456!", "encodedOldPass")).thenReturn(false);
        when(passwordEncoder.encode("NewPass456!")).thenReturn("encodedNewPass");

        userService.changePassword(owner.getEmail(), request);

        verify(auditLogService, times(1)).logAction(
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq("PASSWORD_CHANGED"),
                eq("User changed account password")
        );
    }

    @Test
    @DisplayName("Consent Management: Updating consents produces USER_CONSENT_UPDATED audit event")
    void testUpdateConsentAudited() {
        UpdateConsentRequest request = new UpdateConsentRequest();
        UpdateConsentRequest.ConsentItem item = new UpdateConsentRequest.ConsentItem(
                "MARKETING_COMMUNICATIONS", false, "1.0"
        );
        request.setPreferences(List.of(item));

        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(userConsentRepository.findByUserIdAndConsentType(eq(owner.getId()), any()))
                .thenReturn(Optional.empty());

        lifecycleService.updateConsents(owner.getId(), request, "127.0.0.1", "JUnit-Agent");

        verify(auditLogService, times(1)).logAction(
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq("USER_CONSENT_UPDATED"),
                contains("Updated consent preferences")
        );
    }

    @Test
    @DisplayName("Data Lifecycle: Requesting account deletion produces ACCOUNT_DELETION_REQUESTED audit event")
    void testAccountDeletionAudited() {
        CreateDeletionRequest request = new CreateDeletionRequest();
        request.setConfirmationPassword("CorrectPassword123!");
        request.setReason("Relocating");

        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        owner.setPassword("encodedPassword");
        when(passwordEncoder.matches("CorrectPassword123!", "encodedPassword")).thenReturn(true);
        when(companyMemberRepository.findByUserId(owner.getId()))
                .thenReturn(Collections.emptyList());
        when(deletionRequestRepository.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(eq(owner.getId()), any()))
                .thenReturn(Optional.empty());
        when(deletionRequestRepository.save(any(UserDeletionRequest.class))).thenAnswer(i -> {
            UserDeletionRequest req = i.getArgument(0);
            req.setId(99L);
            return req;
        });

        lifecycleService.requestAccountDeletion(owner.getId(), request);

        verify(auditLogService, times(1)).logAction(
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq(owner.getId()),
                eq(owner.getEmail()),
                eq("ACCOUNT_DELETION_REQUESTED"),
                contains("Scheduled account deletion")
        );
    }
}
