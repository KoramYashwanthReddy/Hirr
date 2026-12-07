package com.hyrrapp.modules.candidate;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.candidate.service.impl.CandidateProfileServiceImpl;
import com.hyrrapp.modules.candidate.service.impl.CandidateResumeServiceImpl;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Integration and Verification Suite for Module 20:
 * Candidate Profile and Resume Management.
 *
 * Verifies:
 * 1. Profile lifecycle, core information, and deterministic completeness calculation
 * 2. Profile visibility controls (PUBLIC, AUTHENTICATED, PRIVATE) and access authorization
 * 3. Skills normalization, case-insensitive duplicate prevention, and proficiency tracking
 * 4. Employment & Education history validation (date ranges, completion years, current job)
 * 5. Resume upload, magic-byte inspection (%PDF, PK), checksum computation, and path traversal protection
 * 6. Default resume management (automatic default, promotion, single primary invariant)
 * 7. Resume versioning lineage (v1 -> v2, parent document linking, non-destructive versioning)
 * 8. Job Application resume binding (immutable historical preservation, recruiter authorized download)
 * 9. Security & IDOR protections (cross-candidate isolation, tamper prevention)
 * 10. Reliable transactional outbox event emission and Redis cache invalidation
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 20: Candidate Profile & Resume Management Verification")
class CandidateProfileAndResumeManagementIntegrationTest {

    // Common Mocks
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserExperienceProfileRepository experienceProfileRepository;
    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock
    private UserProfilePrivacyRepository privacyRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private UserExperienceRepository experienceRepository;
    @Mock
    private UserEducationRepository educationRepository;
    @Mock
    private UserCertificationRepository certificationRepository;
    @Mock
    private UserProjectRepository projectRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private ProfileCompletionService profileCompletionService;
    @Mock
    private ProfileDocumentStorageService documentStorageService;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private TransactionalOutboxService outboxService;
    @Mock
    private CacheManager cacheManager;
    @Mock
    private Cache candidateCache;
    @Mock
    private Cache dashboardCache;

    private CandidateProfileServiceImpl profileService;
    private CandidateResumeServiceImpl resumeService;

    private User candidateUser;
    private User otherCandidateUser;
    private User recruiterUser;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal otherCandidatePrincipal;
    private UserPrincipal recruiterPrincipal;

    @BeforeEach
    void setUp() {
        ObjectProvider<TransactionalOutboxService> outboxProvider = mock(ObjectProvider.class);
        when(outboxProvider.getIfAvailable()).thenReturn(outboxService);

        ObjectProvider<CacheManager> cacheProvider = mock(ObjectProvider.class);
        when(cacheProvider.getIfAvailable()).thenReturn(cacheManager);
        when(cacheManager.getCache("hirr_candidates")).thenReturn(candidateCache);
        when(cacheManager.getCache("hirr_dashboard")).thenReturn(dashboardCache);

        profileService = new CandidateProfileServiceImpl(
                userRepository,
                userProfileRepository,
                experienceProfileRepository,
                jobPreferenceRepository,
                privacyRepository,
                userSkillRepository,
                skillRepository,
                experienceRepository,
                educationRepository,
                certificationRepository,
                projectRepository,
                userDocumentRepository,
                profileCompletionService,
                outboxProvider,
                cacheProvider
        );

        resumeService = new CandidateResumeServiceImpl(
                userRepository,
                userDocumentRepository,
                documentStorageService,
                jobApplicationRepository,
                outboxProvider,
                cacheProvider
        );
        org.springframework.test.util.ReflectionTestUtils.setField(resumeService, "applicationRecruiterAuthorization",
                mock(com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization.class));
        org.springframework.test.util.ReflectionTestUtils.setField(resumeService, "fairHiringService",
                mock(com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService.class,
                        invocation -> "isResumeDownloadAllowed".equals(invocation.getMethod().getName())
                                ? true : org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation)));

        // Setup candidate user 1
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .firstName("Yashwanth")
                .lastName("Reddy")
                .role(Role.USER)
                .active(true)
                .createdAt(LocalDateTime.now().minusDays(30))
                .updatedAt(LocalDateTime.now())
                .build();
        candidatePrincipal = UserPrincipal.create(candidateUser);

        // Setup candidate user 2
        otherCandidateUser = User.builder()
                .id(102L)
                .email("other@example.com")
                .firstName("Bob")
                .lastName("Smith")
                .role(Role.USER)
                .active(true)
                .createdAt(LocalDateTime.now().minusDays(20))
                .updatedAt(LocalDateTime.now())
                .build();
        otherCandidatePrincipal = UserPrincipal.create(otherCandidateUser);

        // Setup recruiter user
        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@acme.com")
                .firstName("Sarah")
                .lastName("Connor")
                .role(Role.RECRUITER)
                .active(true)
                .build();
        recruiterPrincipal = UserPrincipal.create(recruiterUser);

        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(otherCandidateUser));
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(102L)).thenReturn(Optional.of(otherCandidateUser));
    }

    // =========================================================================
    // 1. Profile Lifecycle & Completeness Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Candidate Profile Lifecycle & Completeness")
    class ProfileLifecycleTests {

        @Test
        @DisplayName("Should retrieve authenticated candidate profile with completeness score")
        void shouldRetrieveMyProfile() {
            UserProfile userProfile = UserProfile.builder()
                    .user(candidateUser)
                    .headline("Principal Software Engineer")
                    .aboutSummary("10+ years designing distributed systems")
                    .currentPosition("Lead Architect")
                    .phone("+91-9876543210")
                    .city("Bangalore")
                    .country("India")
                    .build();
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(userProfile));
            when(profileCompletionService.getCompletionPercentage(101L)).thenReturn(85);

            CandidateProfileDto profile = profileService.getMyProfile(candidatePrincipal);

            assertThat(profile).isNotNull();
            assertThat(profile.getCandidateId()).isEqualTo(101L);
            assertThat(profile.getFullName()).isEqualTo("Yashwanth Reddy");
            assertThat(profile.getHeadline()).isEqualTo("Principal Software Engineer");
            assertThat(profile.getSummary()).isEqualTo("10+ years designing distributed systems");
            assertThat(profile.getCompletionPercentage()).isEqualTo(85);
        }

        @Test
        @DisplayName("Should update candidate profile core information and emit outbox event")
        void shouldUpdateProfileCoreInfo() {
            UserProfile userProfile = UserProfile.builder()
                    .user(candidateUser)
                    .headline("Old Headline")
                    .build();
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(userProfile));
            when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(i -> i.getArgument(0));

            java.util.concurrent.atomic.AtomicReference<UserExperienceProfile> savedExp = new java.util.concurrent.atomic.AtomicReference<>();
            when(experienceProfileRepository.save(any(UserExperienceProfile.class))).thenAnswer(i -> {
                UserExperienceProfile p = i.getArgument(0);
                savedExp.set(p);
                return p;
            });
            when(experienceProfileRepository.findByUserId(101L)).thenAnswer(i -> Optional.ofNullable(savedExp.get()));

            CandidateProfileUpdateRequest request = CandidateProfileUpdateRequest.builder()
                    .headline("Staff Software Engineer")
                    .summary("Cloud-native microservices specialist")
                    .currentJobTitle("Staff Engineer")
                    .totalYearsOfExperience(8)
                    .city("Hyderabad")
                    .country("India")
                    .websiteUrl("https://yashwanth.dev")
                    .build();

            CandidateProfileDto updated = profileService.updateMyProfile(candidatePrincipal, request);

            assertThat(updated.getHeadline()).isEqualTo("Staff Software Engineer");
            assertThat(updated.getSummary()).isEqualTo("Cloud-native microservices specialist");
            assertThat(updated.getCurrentJobTitle()).isEqualTo("Staff Engineer");
            assertThat(updated.getTotalYearsOfExperience()).isEqualTo(8);

            // Verify cache eviction
            verify(candidateCache).evict(101L);
            verify(dashboardCache).evict(101L);

            // Verify Outbox Event
            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("candidate.profile.updated");
            assertThat(captor.getValue().getAggregateId()).isEqualTo("101");
        }

        @Test
        @DisplayName("Should calculate deterministic completeness score with missing section guidance")
        void shouldCalculateCompletenessScore() {
            ProfileCompletionResponse expected = ProfileCompletionResponse.builder()
                    .totalPercentage(70)
                    .foundationCompleted(true)
                    .missingSections(List.of(
                            ProfileCompletionResponse.MissingSection.builder()
                                    .key("RESUME")
                                    .title("Upload Resume")
                                    .priority("HIGH")
                                    .build()
                    ))
                    .build();
            when(profileCompletionService.calculateProfileCompletion(101L)).thenReturn(expected);

            ProfileCompletionResponse result = profileService.getMyCompleteness(candidatePrincipal);

            assertThat(result.getTotalPercentage()).isEqualTo(70);
            assertThat(result.getMissingSections()).hasSize(1);
            assertThat(result.getMissingSections().get(0).getKey()).isEqualTo("RESUME");
        }
    }

    // =========================================================================
    // 2. Profile Visibility & Access Control Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Profile Visibility & Access Control")
    class ProfileVisibilityTests {

        @Test
        @DisplayName("Should allow viewing public profile by another user")
        void shouldAllowViewingPublicProfile() {
            UserProfilePrivacy privacy = UserProfilePrivacy.builder()
                    .user(candidateUser)
                    .visibilityMode(ProfileVisibilityMode.PUBLIC)
                    .build();
            when(privacyRepository.findByUserId(101L)).thenReturn(Optional.of(privacy));

            CandidateProfileDto profile = profileService.getCandidateProfile(101L, otherCandidatePrincipal);

            assertThat(profile).isNotNull();
            assertThat(profile.getCandidateId()).isEqualTo(101L);
            // Non-self viewer should not see private candidate email or phone
            assertThat(profile.getEmail()).isNull();
            assertThat(profile.getPhone()).isNull();
        }

        @Test
        @DisplayName("Should deny access when candidate profile is marked PRIVATE")
        void shouldDenyAccessToPrivateProfile() {
            UserProfilePrivacy privacy = UserProfilePrivacy.builder()
                    .user(candidateUser)
                    .visibilityMode(ProfileVisibilityMode.PRIVATE)
                    .build();
            when(privacyRepository.findByUserId(101L)).thenReturn(Optional.of(privacy));

            assertThatThrownBy(() -> profileService.getCandidateProfile(101L, otherCandidatePrincipal))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("private");
        }

        @Test
        @DisplayName("Should allow candidate to view their own profile even if marked PRIVATE")
        void shouldAllowOwnerToViewOwnPrivateProfile() {
            UserProfilePrivacy privacy = UserProfilePrivacy.builder()
                    .user(candidateUser)
                    .visibilityMode(ProfileVisibilityMode.PRIVATE)
                    .build();
            when(privacyRepository.findByUserId(101L)).thenReturn(Optional.of(privacy));

            CandidateProfileDto profile = profileService.getCandidateProfile(101L, candidatePrincipal);

            assertThat(profile).isNotNull();
            assertThat(profile.getCandidateId()).isEqualTo(101L);
            assertThat(profile.getEmail()).isEqualTo("candidate@example.com");
        }

        @Test
        @DisplayName("Should update profile visibility mode and record event")
        void shouldUpdateProfileVisibility() {
            java.util.concurrent.atomic.AtomicReference<UserProfilePrivacy> savedPrivacy = new java.util.concurrent.atomic.AtomicReference<>();
            when(privacyRepository.save(any(UserProfilePrivacy.class))).thenAnswer(i -> {
                UserProfilePrivacy p = i.getArgument(0);
                savedPrivacy.set(p);
                return p;
            });
            when(privacyRepository.findByUserId(101L)).thenAnswer(i -> Optional.ofNullable(savedPrivacy.get()));

            CandidateProfileVisibilityRequest request = new CandidateProfileVisibilityRequest("PRIVATE");
            CandidateProfileDto updated = profileService.updateMyVisibility(candidatePrincipal, request);

            assertThat(updated.getVisibility()).isEqualTo("PRIVATE");
            verify(candidateCache).evict(101L);
            verify(outboxService).recordEnvelope(argThat(env -> env.getEventType().equals("candidate.profile.visibility_changed")));
        }
    }

    // =========================================================================
    // 3. Skills Management Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Skills Management & Invariants")
    class SkillsManagementTests {

        @Test
        @DisplayName("Should add new candidate skill successfully")
        void shouldAddCandidateSkill() {
            when(userSkillRepository.findByUserId(101L)).thenReturn(Collections.emptyList());
            when(skillRepository.findByNameIgnoreCase("Java")).thenReturn(Optional.empty());
            when(skillRepository.save(any(Skill.class))).thenAnswer(i -> {
                Skill s = i.getArgument(0);
                s.setId(1L);
                return s;
            });
            when(userSkillRepository.save(any(UserSkill.class))).thenAnswer(i -> {
                UserSkill us = i.getArgument(0);
                us.setId(10L);
                return us;
            });

            CandidateSkillDto request = CandidateSkillDto.builder()
                    .skillName("Java")
                    .experienceYears(5)
                    .proficiencyLevel("EXPERT")
                    .primary(true)
                    .build();

            CandidateSkillDto created = profileService.addSkill(candidatePrincipal, request);

            assertThat(created).isNotNull();
            assertThat(created.getId()).isEqualTo(10L);
            assertThat(created.getSkillName()).isEqualTo("Java");
            assertThat(created.getExperienceYears()).isEqualTo(5);
            assertThat(created.getPrimary()).isTrue();

            verify(userSkillRepository).save(any(UserSkill.class));
            verify(outboxService).recordEnvelope(argThat(env -> env.getEventType().equals("candidate.skills.updated")));
        }

        @Test
        @DisplayName("Should prevent duplicate skill addition for the same candidate")
        void shouldRejectDuplicateSkill() {
            Skill existingSkill = Skill.builder().id(1L).name("Java").build();
            UserSkill existingUserSkill = UserSkill.builder()
                    .id(10L)
                    .user(candidateUser)
                    .skill(existingSkill)
                    .build();
            when(userSkillRepository.findByUserId(101L)).thenReturn(List.of(existingUserSkill));

            CandidateSkillDto duplicateRequest = CandidateSkillDto.builder()
                    .skillName("  java  ")
                    .build();

            assertThatThrownBy(() -> profileService.addSkill(candidatePrincipal, duplicateRequest))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("already added");
        }

        @Test
        @DisplayName("Should prevent modifying another candidate's skill (IDOR)")
        void shouldPreventUnauthorizedSkillModification() {
            Skill skill = Skill.builder().id(1L).name("Docker").build();
            UserSkill otherUserSkill = UserSkill.builder()
                    .id(99L)
                    .user(otherCandidateUser) // belongs to user 102
                    .skill(skill)
                    .build();
            when(userSkillRepository.findById(99L)).thenReturn(Optional.of(otherUserSkill));

            CandidateSkillDto update = CandidateSkillDto.builder().proficiencyLevel("ADVANCED").build();

            assertThatThrownBy(() -> profileService.updateSkill(candidatePrincipal, 99L, update))
                    .isInstanceOf(AccessDeniedException.class);
        }
    }

    // =========================================================================
    // 4. Employment & Education History Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Employment & Education History Validation")
    class HistoryValidationTests {

        @Test
        @DisplayName("Should add employment record with valid timeline")
        void shouldAddEmploymentRecord() {
            when(experienceRepository.save(any(UserExperience.class))).thenAnswer(i -> {
                UserExperience exp = i.getArgument(0);
                exp.setId(50L);
                return exp;
            });

            CandidateEmploymentDto dto = CandidateEmploymentDto.builder()
                    .companyName("Acme Corp")
                    .jobTitle("Senior Backend Engineer")
                    .startDate(LocalDate.of(2021, 1, 1))
                    .endDate(LocalDate.of(2023, 6, 1))
                    .current(false)
                    .description("Designed resilient microservices")
                    .build();

            CandidateEmploymentDto saved = profileService.addEmployment(candidatePrincipal, dto);

            assertThat(saved.getId()).isEqualTo(50L);
            assertThat(saved.getCompanyName()).isEqualTo("Acme Corp");
            assertThat(saved.getJobTitle()).isEqualTo("Senior Backend Engineer");
            assertThat(saved.getCurrent()).isFalse();
        }

        @Test
        @DisplayName("Should reject employment record when end date precedes start date")
        void shouldRejectInvalidEmploymentDates() {
            CandidateEmploymentDto dto = CandidateEmploymentDto.builder()
                    .companyName("Acme Corp")
                    .jobTitle("Engineer")
                    .startDate(LocalDate.of(2023, 1, 1))
                    .endDate(LocalDate.of(2021, 1, 1)) // Invalid
                    .build();

            assertThatThrownBy(() -> profileService.addEmployment(candidatePrincipal, dto))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("end date cannot precede start date");
        }

        @Test
        @DisplayName("Should reject education record when completion year precedes start year")
        void shouldRejectInvalidEducationYears() {
            CandidateEducationDto dto = CandidateEducationDto.builder()
                    .institution("MIT")
                    .degree("B.Tech Computer Science")
                    .startYear(2024)
                    .endYear(2020) // Invalid
                    .build();

            assertThatThrownBy(() -> profileService.addEducation(candidatePrincipal, dto))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("completion year cannot precede start year");
        }
    }

    // =========================================================================
    // 5. Resume Upload, Storage & Validation Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Resume Upload & File Security")
    class ResumeUploadTests {

        @Test
        @DisplayName("Should successfully upload genuine PDF resume with %PDF magic bytes and SHA-256")
        void shouldUploadGenuinePdfResume() {
            byte[] genuinePdfBytes = new byte[]{0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x34}; // %PDF-1.4
            MockMultipartFile file = new MockMultipartFile(
                    "file",
                    "my_resume.pdf",
                    "application/pdf",
                    genuinePdfBytes
            );

            when(documentStorageService.storeDocument(eq(101L), eq("my_resume.pdf"), any())).thenReturn("users/101/2026/04/abc-my_resume.pdf");
            when(userDocumentRepository.existsByUserIdAndPrimaryTrue(101L)).thenReturn(false);
            when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(i -> {
                UserDocument d = i.getArgument(0);
                d.setId(301L);
                return d;
            });

            CandidateResumeDto result = resumeService.uploadResume(candidatePrincipal, file, "Standard Resume", true);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(301L);
            assertThat(result.getOriginalFilename()).isEqualTo("my_resume.pdf");
            assertThat(result.getPrimary()).isTrue();
            assertThat(result.getVersion()).isEqualTo(1);
            assertThat(result.getActive()).isTrue();
            assertThat(result.getFileChecksum()).isNotNull();

            // Verify Outbox Event
            verify(outboxService).recordEnvelope(argThat(env ->
                    env.getEventType().equals("candidate.resume.uploaded") &&
                            Long.valueOf(301L).equals(((Map<?, ?>) env.getPayload()).get("resumeId"))
            ));
        }

        @Test
        @DisplayName("Should reject fake PDF file that fails %PDF magic byte signature check")
        void shouldRejectFakePdfFile() {
            byte[] fakePdfBytes = "This is plain text disguised as pdf".getBytes();
            MockMultipartFile file = new MockMultipartFile(
                    "file",
                    "exploit.pdf",
                    "application/pdf",
                    fakePdfBytes
            );

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, "Fake", false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("magic-byte header (%PDF)");
        }

        @Test
        @DisplayName("Should reject unauthorized file extension (e.g. .exe, .sh, .bat)")
        void shouldRejectDisallowedFileExtension() {
            MockMultipartFile file = new MockMultipartFile(
                    "file",
                    "malware.exe",
                    "application/octet-stream",
                    new byte[]{1, 2, 3, 4}
            );

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, "Malware", false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Unsupported resume file format");
        }

        @Test
        @DisplayName("Should reject path traversal filename attempts")
        void shouldRejectPathTraversalFilename() {
            MockMultipartFile file = new MockMultipartFile(
                    "file",
                    "../../etc/passwd.pdf",
                    "application/pdf",
                    new byte[]{0x25, 0x50, 0x44, 0x46}
            );

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, "Traversal", false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid or unsafe filename");
        }

        @Test
        @DisplayName("Should reject oversized resume file (> 10MB)")
        void shouldRejectOversizedFile() {
            byte[] oversizedBytes = new byte[11 * 1024 * 1024]; // 11MB
            MockMultipartFile file = new MockMultipartFile(
                    "file",
                    "huge.pdf",
                    "application/pdf",
                    oversizedBytes
            );

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, "Huge", false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("exceeds maximum permitted limit of 10MB");
        }
    }

    // =========================================================================
    // 6. Resume Versioning & Lineage Tests
    // =========================================================================
    @Nested
    @DisplayName("6. Resume Versioning & Lineage")
    class ResumeVersioningTests {

        @Test
        @DisplayName("Should upload new version of existing resume and increment version number")
        void shouldUploadNewResumeVersion() {
            UserDocument parentResume = UserDocument.builder()
                    .id(301L)
                    .user(candidateUser)
                    .originalFilename("resume_v1.pdf")
                    .version(1)
                    .primary(true)
                    .active(true)
                    .storageReference("users/101/2026/01/v1.pdf")
                    .build();
            when(userDocumentRepository.findById(301L)).thenReturn(Optional.of(parentResume));

            byte[] pdfBytes = new byte[]{0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x35};
            MockMultipartFile file = new MockMultipartFile("file", "resume_v2.pdf", "application/pdf", pdfBytes);

            when(documentStorageService.storeDocument(eq(101L), eq("resume_v2.pdf"), any())).thenReturn("users/101/2026/04/v2.pdf");
            when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(i -> {
                UserDocument d = i.getArgument(0);
                if (d.getId() == null) d.setId(302L);
                return d;
            });

            CandidateResumeDto newVersion = resumeService.uploadResumeVersion(candidatePrincipal, 301L, file, "Updated with 2026 experience");

            assertThat(newVersion.getId()).isEqualTo(302L);
            assertThat(newVersion.getVersion()).isEqualTo(2);
            assertThat(newVersion.getParentDocumentId()).isEqualTo(301L);
            assertThat(newVersion.getPrimary()).isTrue();

            // Verify parent document primary flag was removed but record remains preserved
            assertThat(parentResume.getPrimary()).isFalse();

            // Verify Outbox event
            verify(outboxService).recordEnvelope(argThat(env ->
                    env.getEventType().equals("candidate.resume.version_created") &&
                            Long.valueOf(301L).equals(((Map<?, ?>) env.getPayload()).get("parentResumeId"))
            ));
        }

        @Test
        @DisplayName("Should retrieve full version lineage for a resume")
        void shouldRetrieveVersionLineage() {
            UserDocument v1 = UserDocument.builder().id(301L).user(candidateUser).version(1).originalFilename("v1.pdf").build();
            UserDocument v2 = UserDocument.builder().id(302L).user(candidateUser).version(2).parentDocumentId(301L).originalFilename("v2.pdf").build();

            when(userDocumentRepository.findById(302L)).thenReturn(Optional.of(v2));
            when(userDocumentRepository.findByParentDocumentIdOrIdOrderByVersionAsc(301L, 301L)).thenReturn(List.of(v1, v2));

            List<CandidateResumeDto> history = resumeService.getResumeVersions(candidatePrincipal, 302L);

            assertThat(history).hasSize(2);
            assertThat(history.get(0).getVersion()).isEqualTo(1);
            assertThat(history.get(1).getVersion()).isEqualTo(2);
        }
    }

    // =========================================================================
    // 7. Default Resume & Soft Deactivation Tests
    // =========================================================================
    @Nested
    @DisplayName("7. Default Resume & Soft Deactivation")
    class DefaultAndDeactivationTests {

        @Test
        @DisplayName("Should switch default resume safely and uncheck previous default")
        void shouldSwitchDefaultResume() {
            UserDocument oldDefault = UserDocument.builder().id(301L).user(candidateUser).primary(true).active(true).build();
            UserDocument newDefault = UserDocument.builder().id(302L).user(candidateUser).primary(false).active(true).build();

            when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(302L, 101L)).thenReturn(Optional.of(newDefault));
            when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(101L)).thenReturn(Optional.of(oldDefault));

            resumeService.setDefaultResume(candidatePrincipal, 302L);

            assertThat(oldDefault.getPrimary()).isFalse();
            assertThat(newDefault.getPrimary()).isTrue();
            verify(userDocumentRepository).save(oldDefault);
            verify(userDocumentRepository).save(newDefault);
            verify(outboxService).recordEnvelope(argThat(env -> env.getEventType().equals("candidate.resume.default_changed")));
        }

        @Test
        @DisplayName("Should soft-deactivate resume to prevent breaking past job application bindings")
        void shouldSoftDeactivateResume() {
            UserDocument doc = UserDocument.builder()
                    .id(301L)
                    .user(candidateUser)
                    .primary(true)
                    .active(true)
                    .build();
            when(userDocumentRepository.findById(301L)).thenReturn(Optional.of(doc));

            resumeService.deactivateOrDeleteResume(candidatePrincipal, 301L);

            assertThat(doc.getActive()).isFalse();
            assertThat(doc.getPrimary()).isFalse();
            verify(userDocumentRepository).save(doc);
            verify(outboxService).recordEnvelope(argThat(env -> env.getEventType().equals("candidate.resume.deleted")));
        }
    }

    // =========================================================================
    // 8. Job Application Integration & Recruiter Access Tests
    // =========================================================================
    @Nested
    @DisplayName("8. Job Application Integration & Recruiter Authorization")
    class ApplicationIntegrationTests {

        @Test
        @DisplayName("Should allow authorized recruiter to download resume bound to an application")
        void shouldAllowRecruiterToDownloadBoundResume() {
            JobApplication application = JobApplication.builder()
                    .id(701L)
                    .user(candidateUser)
                    .resumeDocumentId(301L) // bound to resume 301
                    .companyName("Acme Corp")
                    .build();
            when(jobApplicationRepository.findById(701L)).thenReturn(Optional.of(application));

            UserDocument doc = UserDocument.builder()
                    .id(301L)
                    .user(candidateUser)
                    .storageReference("users/101/resume.pdf")
                    .build();
            when(userDocumentRepository.findById(301L)).thenReturn(Optional.of(doc));
            when(documentStorageService.retrieveDocument("users/101/resume.pdf")).thenReturn(new byte[]{0x25, 0x50, 0x44, 0x46});

            byte[] downloaded = resumeService.downloadApplicationResume(recruiterPrincipal, 701L, 301L);

            assertThat(downloaded).isNotEmpty();
            assertThat(downloaded[0]).isEqualTo((byte) 0x25);
        }

        @Test
        @DisplayName("Should reject recruiter when requested resume is not bound to the specified application")
        void shouldRejectRecruiterForUnboundResume() {
            JobApplication application = JobApplication.builder()
                    .id(701L)
                    .user(candidateUser)
                    .resumeDocumentId(301L)
                    .build();
            when(jobApplicationRepository.findById(701L)).thenReturn(Optional.of(application));

            // Recruiter attempts to access resume 999 which is not bound to application 701
            assertThatThrownBy(() -> resumeService.downloadApplicationResume(recruiterPrincipal, 701L, 999L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("not bound to application");
        }

        @Test
        @DisplayName("Should deny arbitrary candidate from downloading another candidate's private resume (IDOR)")
        void shouldPreventCandidateDownloadingOtherCandidateResume() {
            UserDocument otherDoc = UserDocument.builder()
                    .id(305L)
                    .user(otherCandidateUser) // belongs to user 102
                    .storageReference("users/102/secret.pdf")
                    .build();
            when(userDocumentRepository.findById(305L)).thenReturn(Optional.of(otherDoc));

            // Candidate 101 attempts to download Candidate 102's resume
            assertThatThrownBy(() -> resumeService.downloadResume(candidatePrincipal, 305L))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("permission");
        }
    }
}
