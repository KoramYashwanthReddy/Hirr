package com.hyrrapp.modules.candidate;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.candidate.service.impl.CandidateProfileServiceImpl;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 12: Candidate Identity, Profile & Recruitment Record Management Test Suite.
 *
 * Verifies:
 * 1. Canonical candidate identity resolution & inactive/suspended account protection (Workstream A)
 * 2. Idempotent candidate profile initialization & safe partial updates (Workstream B)
 * 3. Professional experience & education date validation and cross-candidate ownership enforcement (Workstream C)
 * 4. Skills duplicate prevention and proficiency management (Workstream D)
 * 5. Profile completeness calculation & privacy visibility boundaries (Workstreams E & F)
 * 6. Recruitment record relationships: sanitized milestone progression without leaking internal notes (Workstream G, REC-008)
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 12: Candidate Identity, Profile & Recruitment Record Tests")
class CandidateIdentityProfileAndRecruitmentRecordTest {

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
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private JobOfferRepository jobOfferRepository;
    @Mock
    private CacheManager cacheManager;
    @Mock
    private Cache candidateCache;
    @Mock
    private Cache dashboardCache;

    private CandidateProfileServiceImpl profileService;

    private User candidateAlpha;
    private User candidateBeta;
    private User suspendedUser;

    private UserPrincipal principalAlpha;
    private UserPrincipal principalBeta;
    private UserPrincipal principalSuspended;

    @BeforeEach
    void setUp() {
        ObjectProvider cacheProvider = mock(ObjectProvider.class);
        when(cacheProvider.getIfAvailable()).thenReturn(cacheManager);
        when(cacheManager.getCache("hirr_candidates")).thenReturn(candidateCache);
        when(cacheManager.getCache("hirr_dashboard")).thenReturn(dashboardCache);

        ObjectProvider outboxProvider = mock(ObjectProvider.class);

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

        profileService.setJobApplicationRepository(jobApplicationRepository);
        profileService.setInterviewRepository(interviewRepository);
        profileService.setJobOfferRepository(jobOfferRepository);

        // Active candidate Alpha
        candidateAlpha = User.builder()
                .id(101L)
                .email("alpha@example.com")
                .firstName("Alice")
                .lastName("Smith")
                .role(Role.USER)
                .active(true)
                .createdAt(LocalDateTime.now().minusDays(30))
                .updatedAt(LocalDateTime.now())
                .build();
        principalAlpha = UserPrincipal.create(candidateAlpha);

        // Active candidate Beta
        candidateBeta = User.builder()
                .id(102L)
                .email("beta@example.com")
                .firstName("Bob")
                .lastName("Jones")
                .role(Role.USER)
                .active(true)
                .createdAt(LocalDateTime.now().minusDays(20))
                .updatedAt(LocalDateTime.now())
                .build();
        principalBeta = UserPrincipal.create(candidateBeta);

        // Suspended / Inactive candidate
        suspendedUser = User.builder()
                .id(999L)
                .email("suspended@example.com")
                .firstName("Eve")
                .lastName("Banned")
                .role(Role.USER)
                .active(false)
                .build();
        principalSuspended = UserPrincipal.create(suspendedUser);

        when(userRepository.findByEmail("alpha@example.com")).thenReturn(Optional.of(candidateAlpha));
        when(userRepository.findByEmail("beta@example.com")).thenReturn(Optional.of(candidateBeta));
        when(userRepository.findByEmail("suspended@example.com")).thenReturn(Optional.of(suspendedUser));

        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateAlpha));
        when(userRepository.findById(102L)).thenReturn(Optional.of(candidateBeta));
        when(userRepository.findById(999L)).thenReturn(Optional.of(suspendedUser));
    }

    // =========================================================================
    // 1. CANONICAL CANDIDATE IDENTITY & ACCOUNT INVARIANTS (WORKSTREAM A)
    // =========================================================================

    @Test
    @DisplayName("Workstream A: Authenticated candidate retrieves canonical identity and profile")
    void testGetMyProfile_CanonicalIdentity() {
        UserProfile profile = UserProfile.builder()
                .user(candidateAlpha)
                .headline("Staff Software Engineer")
                .aboutSummary("10+ years in distributed systems")
                .country("United States")
                .city("San Francisco")
                .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                .build();

        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(profile));
        when(profileCompletionService.getCompletionPercentage(101L)).thenReturn(85);

        CandidateProfileDto result = profileService.getMyProfile(principalAlpha);

        assertThat(result).isNotNull();
        assertThat(result.getCandidateId()).isEqualTo(101L);
        assertThat(result.getEmail()).isEqualTo("alpha@example.com");
        assertThat(result.getHeadline()).isEqualTo("Staff Software Engineer");
        assertThat(result.getCity()).isEqualTo("San Francisco");
        assertThat(result.getCompletionPercentage()).isEqualTo(85);
    }

    @Test
    @DisplayName("Workstream A: Suspended or inactive candidate account operations are rejected")
    void testSuspendedCandidate_Rejected() {
        assertThatThrownBy(() -> profileService.getMyProfile(principalSuspended))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("suspended or inactive");
    }

    @Test
    @DisplayName("Workstream A: Inactive candidate profile lookup returns 404 to prevent account probing")
    void testGetCandidateProfile_InactiveTargetUser_NotFound() {
        assertThatThrownBy(() -> profileService.getCandidateProfile(999L, principalAlpha))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Candidate not found with ID: 999");
    }

    // =========================================================================
    // 2. PROFILE INITIALIZATION & SAFE PARTIAL UPDATES (WORKSTREAM B)
    // =========================================================================

    @Test
    @DisplayName("Workstream B: Idempotent profile initialization sets defaults without duplicates")
    void testInitializeMyProfile_Idempotent() {
        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(privacyRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(experienceProfileRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(jobPreferenceRepository.findByUserId(101L)).thenReturn(Optional.empty());

        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(privacyRepository.save(any(UserProfilePrivacy.class))).thenAnswer(inv -> inv.getArgument(0));
        when(experienceProfileRepository.save(any(UserExperienceProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(inv -> inv.getArgument(0));

        CandidateProfileDto initialized = profileService.initializeMyProfile(principalAlpha);

        assertThat(initialized).isNotNull();
        assertThat(initialized.getCandidateId()).isEqualTo(101L);
        verify(userProfileRepository, times(1)).save(any(UserProfile.class));
        verify(privacyRepository, times(1)).save(any(UserProfilePrivacy.class));
    }

    @Test
    @DisplayName("Workstream B: Negative years of experience is rejected")
    void testUpdateMyProfile_NegativeExperience_Rejected() {
        CandidateProfileUpdateRequest request = CandidateProfileUpdateRequest.builder()
                .totalYearsOfExperience(-2)
                .build();

        assertThatThrownBy(() -> profileService.updateMyProfile(principalAlpha, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cannot be negative");
    }

    // =========================================================================
    // 3. EXPERIENCE, EDUCATION & SKILLS INTEGRITY (WORKSTREAMS C & D)
    // =========================================================================

    @Test
    @DisplayName("Workstream C: Employment end date preceding start date is rejected")
    void testAddEmployment_InvalidDateRange_Rejected() {
        CandidateEmploymentDto dto = CandidateEmploymentDto.builder()
                .companyName("Acme Corp")
                .jobTitle("Backend Dev")
                .startDate(LocalDate.of(2023, 6, 1))
                .endDate(LocalDate.of(2022, 1, 1))
                .build();

        assertThatThrownBy(() -> profileService.addEmployment(principalAlpha, dto))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("end date cannot precede start date");
    }

    @Test
    @DisplayName("Workstream C: Cross-candidate ownership protection (Candidate A cannot delete Candidate B record)")
    void testDeleteEmployment_CrossCandidateForbidden() {
        UserExperience betaExp = UserExperience.builder()
                .id(501L)
                .user(candidateBeta)
                .companyName("Beta Inc")
                .build();

        when(experienceRepository.findById(501L)).thenReturn(Optional.of(betaExp));

        assertThatThrownBy(() -> profileService.deleteEmployment(principalAlpha, 501L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("do not have permission");
    }

    @Test
    @DisplayName("Workstream D: Duplicate skills for the same candidate are rejected")
    void testAddSkill_Duplicate_Rejected() {
        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        UserSkill existingSkill = UserSkill.builder().id(10L).user(candidateAlpha).skill(javaSkill).build();

        when(userSkillRepository.findByUserId(101L)).thenReturn(List.of(existingSkill));

        CandidateSkillDto duplicateDto = CandidateSkillDto.builder()
                .skillName("java")
                .proficiencyLevel("EXPERT")
                .build();

        assertThatThrownBy(() -> profileService.addSkill(principalAlpha, duplicateDto))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already added");
    }

    // =========================================================================
    // 4. PRIVACY BOUNDARIES & VISIBILITY MODES (WORKSTREAM F)
    // =========================================================================

    @Test
    @DisplayName("Workstream F: Private candidate profile is blocked from cross-candidate viewing")
    void testPrivateProfile_CrossCandidate_Forbidden() {
        UserProfilePrivacy privateSetting = UserProfilePrivacy.builder()
                .user(candidateBeta)
                .visibilityMode(ProfileVisibilityMode.PRIVATE)
                .build();

        when(privacyRepository.findByUserId(102L)).thenReturn(Optional.of(privateSetting));

        assertThatThrownBy(() -> profileService.getCandidateProfile(102L, principalAlpha))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("This candidate profile is private");
    }

    @Test
    @DisplayName("Workstream F: Privacy settings update persists visibility and contact flags")
    void testUpdatePrivacySettings() {
        UserProfilePrivacy currentPrivacy = UserProfilePrivacy.builder()
                .user(candidateAlpha)
                .visibilityMode(ProfileVisibilityMode.PUBLIC)
                .showEmail(false)
                .showPhone(false)
                .recruiterSignal(true)
                .build();

        when(privacyRepository.findByUserId(101L)).thenReturn(Optional.of(currentPrivacy));
        when(privacyRepository.save(any(UserProfilePrivacy.class))).thenAnswer(inv -> inv.getArgument(0));

        CandidatePrivacySettingsDto updateReq = CandidatePrivacySettingsDto.builder()
                .visibilityMode("PRIVATE")
                .showEmail(true)
                .showPhone(false)
                .allowRecruiterDiscovery(false)
                .build();

        CandidatePrivacySettingsDto updated = profileService.updateMyPrivacySettings(principalAlpha, updateReq);

        assertThat(updated).isNotNull();
        assertThat(updated.getVisibilityMode()).isEqualTo("PRIVATE");
        assertThat(updated.getShowEmail()).isTrue();
        assertThat(updated.getAllowRecruiterDiscovery()).isFalse();
    }

    // =========================================================================
    // 5. RECRUITMENT RECORD RELATIONSHIPS & REC-008 SANITIZATION (WORKSTREAM G)
    // =========================================================================

    @Test
    @DisplayName("Workstream G: Candidate application listing sanitizes milestone stages (REC-008)")
    void testGetMyApplications_SanitizedMilestones() {
        JobApplication app = JobApplication.builder()
                .id(7001L)
                .userId(101L)
                .jobId(55L)
                .jobTitle("Lead Platform Engineer")
                .companyId(10L)
                .companyName("Starlight Tech")
                .status(ApplicationStatus.INTERVIEW)
                .appliedDate(LocalDate.now().minusDays(14))
                .createdAt(LocalDateTime.now().minusDays(14))
                .updatedAt(LocalDateTime.now())
                .build();

        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(app));

        Interview upcomingInterview = Interview.builder()
                .id(8801L)
                .application(app)
                .status(InterviewStatus.SCHEDULED)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(LocalDateTime.now().plusDays(3))
                .build();

        when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(7001L))
                .thenReturn(List.of(upcomingInterview));

        when(jobOfferRepository.findByApplicationId(7001L)).thenReturn(Optional.empty());

        List<CandidateApplicationSummaryDto> apps = profileService.getMyApplications(principalAlpha);

        assertThat(apps).hasSize(1);
        CandidateApplicationSummaryDto summary = apps.get(0);
        assertThat(summary.getApplicationId()).isEqualTo(7001L);
        assertThat(summary.getJobTitle()).isEqualTo("Lead Platform Engineer");
        assertThat(summary.getMilestoneStage()).isEqualTo("Interview Stage");
        assertThat(summary.getHasUpcomingInterview()).isTrue();
        assertThat(summary.getUpcomingInterviewType()).isEqualTo("VIDEO");
        assertThat(summary.getOfferExtended()).isFalse();
    }

    @Test
    @DisplayName("Workstream G: Candidate cannot access application records belonging to another candidate")
    void testGetMyApplicationById_CrossCandidate_Forbidden() {
        JobApplication betaApp = JobApplication.builder()
                .id(7002L)
                .userId(102L) // Belongs to Beta
                .companyId(10L)
                .jobTitle("Full Stack Dev")
                .status(ApplicationStatus.APPLIED)
                .build();

        when(jobApplicationRepository.findById(7002L)).thenReturn(Optional.of(betaApp));

        assertThatThrownBy(() -> profileService.getMyApplicationById(principalAlpha, 7002L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("do not have permission");
    }

    @Test
    @DisplayName("Workstream G: Internal draft offers are never leaked to candidate (REC-008)")
    void testGetMyApplications_DraftOffer_HiddenFromCandidate() {
        JobApplication app = JobApplication.builder()
                .id(7003L)
                .userId(101L)
                .jobId(56L)
                .jobTitle("Cloud Architect")
                .status(ApplicationStatus.OFFER)
                .appliedDate(LocalDate.now().minusDays(10))
                .build();

        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(app));
        when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(7003L)).thenReturn(Collections.emptyList());

        // Internal draft offer (pending approval, not yet extended)
        JobOffer draftOffer = JobOffer.builder()
                .id(901L)
                .applicationId(7003L)
                .status(OfferStatus.DRAFT)
                .baseSalary(new BigDecimal("180000.00"))
                .build();

        when(jobOfferRepository.findByApplicationId(7003L)).thenReturn(Optional.of(draftOffer));

        List<CandidateApplicationSummaryDto> apps = profileService.getMyApplications(principalAlpha);

        assertThat(apps).hasSize(1);
        // Candidate must NOT see draft offer as extended
        assertThat(apps.get(0).getOfferExtended()).isFalse();
        assertThat(apps.get(0).getOfferStatus()).isNull();
    }
}

