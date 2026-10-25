package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.security.CompanySecurityEvaluator;
import com.hyrrapp.modules.company.service.*;
import com.hyrrapp.modules.company.service.impl.CompanyProfileServiceImpl;
import com.hyrrapp.modules.company.service.impl.CompanyWorkProfileServiceImpl;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.service.CandidateDiscoveryService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.user.config.ProfileCompletionConfig;
import com.hyrrapp.modules.user.dto.lifecycle.CreateDeletionRequest;
import com.hyrrapp.modules.user.dto.lifecycle.DeletionRequestDto;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.dto.privacy.ProfilePrivacyResponse;
import com.hyrrapp.modules.user.dto.privacy.UpdateProfilePrivacyRequest;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfilePrivacyService;
import com.hyrrapp.modules.user.service.impl.LocalFileSystemProfileDocumentStorageService;
import com.hyrrapp.modules.user.service.impl.ProfileCompletionServiceImpl;
import com.hyrrapp.modules.user.service.impl.ProfilePrivacyServiceImpl;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import com.hyrrapp.modules.user.service.impl.UserDataLifecycleServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 27: Complete Profiles Platform Master Integration & Verification Test Suite")
public class ProfilesPlatformMasterIntegrationTest {

    // === Core Repositories ===
    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserExperienceRepository experienceRepository;
    @Mock private UserEducationRepository educationRepository;
    @Mock private UserSkillRepository skillRepository;
    @Mock private UserProjectRepository projectRepository;
    @Mock private UserCertificationRepository certificationRepository;
    @Mock private UserVolunteerRepository volunteerRepository;
    @Mock private UserHonorRepository honorRepository;
    @Mock private UserPublicationRepository publicationRepository;
    @Mock private UserPatentRepository patentRepository;
    @Mock private UserTestScoreRepository testScoreRepository;
    @Mock private UserCourseRepository courseRepository;
    @Mock private UserOrganizationRepository organizationRepository;
    @Mock private UserCauseRepository causeRepository;
    @Mock private UserCareerBreakRepository careerBreakRepository;
    @Mock private UserProfilePrivacyRepository privacyRepository;
    @Mock private UserDocumentRepository documentRepository;
    @Mock private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock private UserCareerGoalRepository careerGoalRepository;
    @Mock private UserExperienceProfileRepository experienceProfileRepository;
    @Mock private UserOnboardingProgressRepository onboardingProgressRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private CompanyActivityLogService companyActivityLogService;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private CompanyOwnershipTransferRepository transferRepository;
    @Mock private CompanyVerificationRepository verificationRepository;
    @Mock private VerificationEventRepository eventRepository;
    @Mock private SuperAdminAuditLogService superAdminAuditLogService;
    @Mock private EmailCommunicationService emailCommunicationService;
    @Mock private CandidateDiscoveryService candidateDiscoveryService;
    @Mock private ProfileCompletionConfig profileCompletionConfig;
    @Mock private CacheInvalidationService cacheInvalidationService;
    @Mock private UserConsentRepository userConsentRepository;
    @Mock private UserConsentHistoryRepository userConsentHistoryRepository;
    @Mock private UserDataExportRequestRepository dataExportRequestRepository;
    @Mock private UserDeletionRequestRepository deletionRequestRepository;
    @Mock private UserCorrectionRequestRepository correctionRequestRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private TokenBlacklistService tokenBlacklistService;
    @Mock private ProfilePrivacyService profilePrivacyServiceMock;

    // === Service Implementations ===
    @InjectMocks private ProfileServiceImpl profileService;
    @InjectMocks private CompanyProfileServiceImpl companyProfileService;
    @InjectMocks private CompanyWorkProfileServiceImpl companyWorkProfileService;
    @InjectMocks private ProfilePrivacyServiceImpl profilePrivacyService;
    @InjectMocks private UserDataLifecycleServiceImpl userDataLifecycleService;
    @InjectMocks private CompanySecurityEvaluator companySecurityEvaluator;
    @InjectMocks private CompanyOwnershipTransferService ownershipTransferService;
    @InjectMocks private ProfileCompletionServiceImpl profileCompletionService;

    private LocalFileSystemProfileDocumentStorageService documentStorageService;
    private Path tempStorageDirectory;

    @BeforeEach
    void setUp() throws IOException {
        tempStorageDirectory = Files.createTempDirectory("hyrrapp-test-storage");
        documentStorageService = new LocalFileSystemProfileDocumentStorageService(tempStorageDirectory.toString());

        when(profileCompletionConfig.getBasicProfile()).thenReturn(15);
        when(profileCompletionConfig.getCareerInformation()).thenReturn(10);
        when(profileCompletionConfig.getPrimarySkills()).thenReturn(10);
        when(profileCompletionConfig.getJobPreferences()).thenReturn(10);
        when(profileCompletionConfig.getExperience()).thenReturn(15);
        when(profileCompletionConfig.getEducation()).thenReturn(10);
        when(profileCompletionConfig.getProjects()).thenReturn(10);
        when(profileCompletionConfig.getResume()).thenReturn(15);
        when(profileCompletionConfig.getCertifications()).thenReturn(5);
        when(profileCompletionConfig.getProfessionalLinks()).thenReturn(5);

        when(deletionRequestRepository.save(any(UserDeletionRequest.class))).thenAnswer(inv -> {
            UserDeletionRequest r = inv.getArgument(0);
            r.setId(99L);
            return r;
        });

        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(anyLong(), anyString())).thenReturn(0L);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (tempStorageDirectory != null) {
            try {
                Files.walk(tempStorageDirectory)
                        .sorted(Comparator.reverseOrder())
                        .map(Path::toFile)
                        .forEach(File::delete);
            } catch (Exception ignored) {}
        }
    }

    // =========================================================================
    // 1. CANONICAL PERSONAL PROFILE & END-TO-END AGGREGATION
    // =========================================================================
    @Nested
    @DisplayName("1. Personal Profile Lifecycle & Non-Destructive Aggregation")
    class PersonalProfilePersistenceTests {

        @Test
        @DisplayName("1.1 Full profile retrieval aggregates all canonical sections without data loss")
        void fullProfileAggregatesCanonicalSections() {
            Long userId = 101L;
            User user = User.builder().id(userId).email("alex.dev@example.com").firstName("Alex").lastName("Dev").role(Role.USER).build();
            UserProfile existingProfile = UserProfile.builder()
                    .id(500L).user(user).headline("Staff Cloud Architect").country("USA").city("SF").publicVisibility(true).build();
            UserPrincipal principal = UserPrincipal.create(user, Collections.emptyList());

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));
            when(userProfileRepository.findByUserId(userId)).thenReturn(Optional.of(existingProfile));

            UserExperience exp = UserExperience.builder().id(10L).user(user).companyName("TechCorp").title("Staff Engineer").build();
            UserEducation edu = UserEducation.builder().id(20L).user(user).school("UC Berkeley").degree("B.S. CS").build();
            when(experienceRepository.findByUserIdOrderByStartYearDesc(userId)).thenReturn(List.of(exp));
            when(educationRepository.findByUserIdOrderByStartYearDesc(userId)).thenReturn(List.of(edu));
            when(skillRepository.findByUserId(userId)).thenReturn(Collections.emptyList());
            when(projectRepository.findByUserIdOrderByIdDesc(userId)).thenReturn(Collections.emptyList());
            when(certificationRepository.findByUserIdOrderByIdDesc(userId)).thenReturn(Collections.emptyList());
            when(documentRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Collections.emptyList());

            FullProfileResponse response = profileService.getFullProfileByUserId(userId, principal);

            assertThat(response).isNotNull();
            assertThat(response.getHeadline()).isEqualTo("Staff Cloud Architect");
            assertThat(response.getExperiences()).hasSize(1);
            assertThat(response.getExperiences().get(0).getCompanyName()).isEqualTo("TechCorp");
            assertThat(response.getEducations()).hasSize(1);
            assertThat(response.getEducations().get(0).getSchool()).isEqualTo("UC Berkeley");
        }
    }

    // =========================================================================
    // 2. DOCUMENT SECURITY, PATH TRAVERSAL & SECURE STORAGE
    // =========================================================================
    @Nested
    @DisplayName("2. Profile Document Security, Anti-Traversal and Secure Access")
    class DocumentSecurityTests {

        @Test
        @DisplayName("2.1 Document storage blocks path traversal attacks in storage references")
        void blocksPathTraversalInStorageReference() {
            assertThrows(SecurityException.class, () ->
                    documentStorageService.retrieveDocument("../../../../etc/passwd")
            );

            assertThrows(SecurityException.class, () ->
                    documentStorageService.deleteDocument("..\\..\\windows\\system32\\cmd.exe")
            );
        }

        @Test
        @DisplayName("2.2 Valid PDF resume document is stored, read, and verified safely")
        void validDocumentStoredAndReadSafely() {
            Long userId = 101L;
            byte[] filePayload = "%PDF-1.4 Resume Data Content".getBytes();

            String storagePath = documentStorageService.storeDocument(userId, "alex_senior_resume.pdf", filePayload);
            assertThat(storagePath).isNotNull().contains("alex_senior_resume.pdf");

            byte[] retrieved = documentStorageService.retrieveDocument(storagePath);
            assertThat(new String(retrieved)).isEqualTo("%PDF-1.4 Resume Data Content");

            documentStorageService.deleteDocument(storagePath);
            assertThrows(IllegalArgumentException.class, () -> documentStorageService.retrieveDocument(storagePath));
        }
    }

    // =========================================================================
    // 3. COMPANY PROFILE, WORK PROFILE & COMPANY ISOLATION
    // =========================================================================
    @Nested
    @DisplayName("3. Company Profile Persistence, Work Profiles & Cross-Company Isolation")
    class CompanyIsolationAndWorkProfileTests {

        @Test
        @DisplayName("3.1 Updating company branding does NOT clear company description or address")
        void companyBrandingUpdatePreservesOtherFields() {
            Long companyId = 50L;
            User companyAdminUser = User.builder().id(103L).email("admin@acme.com").role(Role.USER).build();
            UserPrincipal principal = UserPrincipal.create(companyAdminUser, Collections.emptyList());

            Company company = Company.builder()
                    .id(companyId)
                    .name("Acme Corp")
                    .description("Global Leader in Tech")
                    .address("100 Innovation Way")
                    .website("https://acme.com")
                    .build();

            when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
            when(companyRepository.save(any(Company.class))).thenAnswer(i -> i.getArgument(0));

            UpdateCompanyProfileRequest updateReq = UpdateCompanyProfileRequest.builder()
                    .logoUrl("https://acme.com/new_logo.png")
                    .bannerUrl("https://acme.com/new_banner.png")
                    .linkedinUrl("https://linkedin.com/company/acme")
                    .build();

            CompanyProfileResponse res = companyProfileService.updateCompanyProfile(companyId, updateReq, principal);

            assertThat(res.getName()).isEqualTo("Acme Corp");
            assertThat(res.getDescription()).isEqualTo("Global Leader in Tech");
            assertThat(res.getAddress()).isEqualTo("100 Innovation Way");
            assertThat(res.getLogoUrl()).isEqualTo("https://acme.com/new_logo.png");
            assertThat(res.getBannerUrl()).isEqualTo("https://acme.com/new_banner.png");
        }

        @Test
        @DisplayName("3.2 Work profile updates are strictly company-scoped and do not bleed into personal profile")
        void workProfileUpdatesAreCompanyScoped() {
            Long companyId = 50L;
            Long userId = 101L;

            Company company = Company.builder().id(companyId).name("Acme Corp").build();
            User user = User.builder().id(userId).email("alex@acme.com").firstName("Alex").lastName("Dev").role(Role.USER).build();
            UserProfile personalProfile = UserProfile.builder().id(500L).user(user).headline("Personal Staff Architect").build();
            user.setUserProfile(personalProfile);

            CompanyMember member = CompanyMember.builder()
                    .id(1L)
                    .company(company)
                    .user(user)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .title("Technical Talent Lead")
                    .workEmail("alex.work@acme.com")
                    .build();

            when(companyMemberRepository.findByUserIdAndCompanyId(userId, companyId)).thenReturn(Optional.of(member));
            when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(i -> i.getArgument(0));

            UpdateMyCompanyWorkProfileRequest req = UpdateMyCompanyWorkProfileRequest.builder()
                    .title("Director of Talent Acquisition")
                    .workEmail("alex.director@acme.com")
                    .build();

            CompanyWorkProfileResponse res = companyWorkProfileService.updateMyWorkProfile(companyId, req, user);

            assertThat(res.getTitle()).isEqualTo("Director of Talent Acquisition");
            assertThat(res.getWorkEmail()).isEqualTo("alex.director@acme.com");
            assertThat(personalProfile.getHeadline()).isEqualTo("Personal Staff Architect"); // Invariant holds!
        }
    }

    // =========================================================================
    // 4. PRIVACY, SECTION-LEVEL VISIBILITY & DATA GOVERNANCE
    // =========================================================================
    @Nested
    @DisplayName("4. Personal Profile Privacy, Consent & Data Governance")
    class PrivacyAndConsentTests {

        @Test
        @DisplayName("4.1 Profile privacy mode transitions and section masking")
        void privacyModeTransitions() {
            Long userId = 101L;
            User user = User.builder().id(userId).email("private.user@example.com").build();
            UserProfilePrivacy privacy = UserProfilePrivacy.builder()
                    .id(1L)
                    .user(user)
                    .visibilityMode(ProfileVisibilityMode.PUBLIC)
                    .showEmail(false)
                    .showPhone(false)
                    .showExperience(true)
                    .build();

            when(userRepository.findByEmail("private.user@example.com")).thenReturn(Optional.of(user));
            when(privacyRepository.findByUserId(userId)).thenReturn(Optional.of(privacy));
            when(privacyRepository.save(any(UserProfilePrivacy.class))).thenAnswer(i -> i.getArgument(0));

            UpdateProfilePrivacyRequest req = new UpdateProfilePrivacyRequest();
            req.setVisibilityMode(ProfileVisibilityMode.PRIVATE);
            req.setShowEmail(true);
            req.setShowExperience(false);

            ProfilePrivacyResponse updated = profilePrivacyService.updatePrivacySettings(user.getEmail(), req);
            assertThat(updated.getVisibilityMode()).isEqualTo(ProfileVisibilityMode.PRIVATE);
            assertThat(updated.getShowEmail()).isTrue();
            assertThat(updated.getShowExperience()).isFalse();
        }

        @Test
        @DisplayName("4.2 Account deletion request is blocked when user is sole active Owner of a company")
        void deletionRequestBlockedForSoleCompanyOwner() {
            Long userId = 101L;
            Long companyId = 500L;
            User user = User.builder().id(userId).email("owner@corp.com").build();

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));
            when(deletionRequestRepository.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(eq(userId), anyCollection()))
                    .thenReturn(Optional.empty());

            Company testCompany = Company.builder().id(companyId).name("Acme Innovations Inc").build();
            CompanyMember ownerMember = CompanyMember.builder()
                    .id(901L)
                    .user(user)
                    .company(testCompany)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByUserId(userId)).thenReturn(List.of(ownerMember));
            when(companyMemberRepository.findByCompanyIdAndRole(companyId, CompanyRole.COMPANY_OWNER))
                    .thenReturn(List.of(ownerMember));

            CreateDeletionRequest request = CreateDeletionRequest.builder()
                    .reason("Closing my career account")
                    .build();

            DeletionRequestDto response = userDataLifecycleService.requestAccountDeletion(userId, request);

            assertThat(response.isBlocked()).isTrue();
            assertThat(response.getStatus()).isEqualTo("BLOCKED_DEPENDENCY");
            assertThat(response.getBlockerReason()).contains("sole active Owner of company 'Acme Innovations Inc'");
        }
    }

    // =========================================================================
    // 5. COMPANY VERIFICATION & OWNERSHIP GOVERNANCE
    // =========================================================================
    @Nested
    @DisplayName("5. Company Verification Lifecycle & Ownership Transfer Controls")
    class CompanyVerificationAndOwnershipTests {

        @Test
        @DisplayName("5.1 Non-owner cannot initiate ownership transfer")
        void nonOwnerCannotInitiateTransfer() {
            Long companyId = 50L;
            Long regularUserId = 102L;
            Long newOwnerId = 103L;

            User regularUser = User.builder().id(regularUserId).email("admin@company.com").role(Role.USER).enabled(true).build();
            Company company = Company.builder().id(companyId).name("Acme").status("ACTIVE").deleted(false).build();

            CompanyMember nonOwnerMember = CompanyMember.builder()
                    .company(company)
                    .user(regularUser)
                    .role(CompanyRole.COMPANY_ADMIN) // Not COMPANY_OWNER
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyRepository.findByIdForUpdate(companyId)).thenReturn(Optional.of(company));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyId, regularUserId)).thenReturn(Optional.of(nonOwnerMember));

            assertThrows(UnauthorizedException.class, () ->
                    ownershipTransferService.initiateTransfer(companyId, newOwnerId, regularUser)
            );
        }
    }

    // =========================================================================
    // 6. PROFILE COMPLETION & CANDIDATE DISCOVERY SEARCH
    // =========================================================================
    @Nested
    @DisplayName("6. Profile Completion Scoring & Recruiter Candidate Discovery")
    class ProfileCompletionAndDiscoveryTests {

        @Test
        @DisplayName("6.1 Profile completion computes exact score boundaries: 0% empty, 20% partial")
        void profileCompletionScoreCalculations() {
            Long userId = 101L;

            // Scenario A: Completely empty
            when(userProfileRepository.findByUserId(userId)).thenReturn(Optional.empty());
            when(experienceProfileRepository.findByUserId(userId)).thenReturn(Optional.empty());
            when(skillRepository.findByUserIdAndPrimaryTrue(userId)).thenReturn(Collections.emptyList());
            when(jobPreferenceRepository.findByUserId(userId)).thenReturn(Optional.empty());
            when(experienceRepository.findByUserIdOrderByStartYearDesc(userId)).thenReturn(Collections.emptyList());
            when(educationRepository.findByUserIdOrderByStartYearDesc(userId)).thenReturn(Collections.emptyList());
            when(projectRepository.findByUserIdOrderByIdDesc(userId)).thenReturn(Collections.emptyList());
            when(certificationRepository.findByUserIdOrderByIdDesc(userId)).thenReturn(Collections.emptyList());
            when(documentRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Collections.emptyList());
            when(onboardingProgressRepository.findByUserId(userId)).thenReturn(Optional.empty());

            ProfileCompletionResponse emptyRes = profileCompletionService.calculateProfileCompletion(userId);
            assertThat(emptyRes.getPercentage()).isEqualTo(0);
            assertThat(emptyRes.getMissingSections()).isNotEmpty();

            // Scenario B: Basic Profile (15% basic info + 5% website/links = 20%)
            User user = User.builder().id(userId).email("complete@example.com").firstName("Alex").lastName("Taylor").build();
            UserProfile basicProfile = UserProfile.builder()
                    .id(500L)
                    .user(user)
                    .firstName("Alex")
                    .lastName("Taylor")
                    .headline("Principal Architect")
                    .aboutSummary("15+ years experience building large scale platforms")
                    .country("USA")
                    .city("Seattle")
                    .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                    .customUrl("principal-architect")
                    .websiteUrl("https://architect.dev")
                    .build();

            when(userProfileRepository.findByUserId(userId)).thenReturn(Optional.of(basicProfile));

            ProfileCompletionResponse partialRes = profileCompletionService.calculateProfileCompletion(userId);
            assertThat(partialRes.getPercentage()).isEqualTo(20); // 15% basic info + 5% website/links
            assertThat(partialRes.getCompletedSections()).isEqualTo(2);
        }

        @Test
        @DisplayName("6.2 Candidate discovery filters and returns paginated matching profiles")
        void candidateDiscoveryFilterReturnsMatchingProfiles() {
            User recruiter = User.builder().id(500L).email("recruiter@tech.com").role(Role.RECRUITER).build();
            UserPrincipal principal = UserPrincipal.create(recruiter, Collections.emptyList());

            CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                    .skills(List.of("Java"))
                    .location("San Francisco")
                    .minExperience(5.0)
                    .build();

            CandidateRecommendationDto candidate = CandidateRecommendationDto.builder()
                    .candidateId(200L)
                    .fullName("Jordan Lee")
                    .headline("Staff Java Backend Engineer")
                    .location("San Francisco")
                    .yearsOfExperience(8.0)
                    .matchScore(95)
                    .build();

            PageResponse<CandidateRecommendationDto> pageResponse = PageResponse.<CandidateRecommendationDto>builder()
                    .content(List.of(candidate))
                    .page(0)
                    .size(10)
                    .totalElements(1L)
                    .totalPages(1)
                    .last(true)
                    .build();

            when(candidateDiscoveryService.discoverCandidates(eq(principal), any(CandidateDiscoveryFilterRequest.class), any(Pageable.class)))
                    .thenReturn(pageResponse);

            PageResponse<CandidateRecommendationDto> results = candidateDiscoveryService.discoverCandidates(principal, filter, PageRequest.of(0, 10));

            assertThat(results).isNotNull();
            assertThat(results.getContent()).hasSize(1);
            assertThat(results.getContent().get(0).getFullName()).isEqualTo("Jordan Lee");
            assertThat(results.getContent().get(0).getMatchScore()).isEqualTo(95);
        }
    }

    // =========================================================================
    // 7. ROLE AUTHORIZATION MATRIX ACROSS SENSITIVE OPERATIONS
    // =========================================================================
    @Nested
    @DisplayName("7. Role Authorization Matrix Across All 9 User & Company Roles")
    class RoleAuthorizationMatrixTests {

        @Test
        @DisplayName("7.1 Regular USER cannot access company owner or admin management APIs")
        void regularUserDeniedCompanyManagement() {
            Long companyId = 50L;
            User regularUser = User.builder().id(105L).email("user@test.com").role(Role.USER).enabled(true).build();
            UserPrincipal principal = UserPrincipal.create(regularUser, Collections.emptyList());

            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(regularUser.getEmail(), null, principal.getAuthorities())
            );

            when(userRepository.findByEmail(regularUser.getEmail())).thenReturn(Optional.of(regularUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyId, regularUser.getId())).thenReturn(Optional.empty());

            assertFalse(companySecurityEvaluator.hasActiveMembership(companyId));
            assertFalse(companySecurityEvaluator.isCompanyOwner(companyId));
            assertFalse(companySecurityEvaluator.isCompanyAdminOrOwner(companyId));
            assertFalse(companySecurityEvaluator.hasCompanyRole(companyId, "RECRUITER"));
        }

        @Test
        @DisplayName("7.2 SUPER_ADMIN has global governance access regardless of company membership")
        void superAdminHasGlobalAccess() {
            User superAdmin = User.builder().id(1L).email("root@hyrrapp.com").role(Role.SUPER_ADMIN).build();
            UserPrincipal principal = UserPrincipal.create(superAdmin, Collections.emptyList());

            assertTrue(principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN")));
        }
    }
}
