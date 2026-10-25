package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.recruiter.controller.RecruiterController;
import com.hyrrapp.modules.recommendation.controller.CandidateDiscoveryController;
import com.hyrrapp.modules.recommendation.criteria.RecommendationSearchFilterValidator;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.service.CandidateDiscoveryService;
import com.hyrrapp.modules.recommendation.service.SimilarCandidateService;
import com.hyrrapp.modules.user.config.ProfileCompletionConfig;
import com.hyrrapp.modules.user.controller.ProfileController;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import com.hyrrapp.modules.user.service.impl.ProfileCompletionServiceImpl;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 26: Profile Completion, Professional Discovery, Recruiter Search & Privacy-Aware Visibility")
public class ProfileCompletionAndRecruiterSearchTest {

    // === Mocks for Profile Completion ===
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserProfilePrivacyRepository privacyRepository;
    @Mock private UserExperienceProfileRepository experienceProfileRepository;
    @Mock private UserSkillRepository userSkillRepository;
    @Mock private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock private UserCareerGoalRepository careerGoalRepository;
    @Mock private UserOnboardingProgressRepository onboardingProgressRepository;
    @Mock private UserExperienceRepository experienceRepository;
    @Mock private UserEducationRepository educationRepository;
    @Mock private UserProjectRepository projectRepository;
    @Mock private UserCertificationRepository certificationRepository;
    @Mock private UserDocumentRepository userDocumentRepository;
    @Mock private ProfileCompletionConfig completionConfig;

    @InjectMocks
    private ProfileCompletionServiceImpl completionService;

    // === Mocks for Recruiter Discovery & Search ===
    @Mock private CandidateDiscoveryService candidateDiscoveryService;
    @Mock private SimilarCandidateService similarCandidateService;
    @Mock private RecommendationSearchFilterValidator searchFilterValidator;

    @InjectMocks
    private CandidateDiscoveryController discoveryController;

    // === Mocks for Recruiter Profile View & Contact Redaction ===
    @Mock private UserRepository userRepository;
    @Mock private com.hyrrapp.modules.application.repository.JobApplicationRepository jobApplicationRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;

    @InjectMocks
    private RecruiterController recruiterController;

    @Mock
    private ProfileServiceImpl profileService;

    @InjectMocks
    private ProfileController profileController;

    private User candidateUser;
    private User recruiterUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserProfile candidateProfile;
    private UserProfilePrivacy candidatePrivacy;

    @BeforeEach
    void setUp() {
        // Wire dependencies via ReflectionTestUtils
        ReflectionTestUtils.setField(profileController, "profileCompletionService", completionService);
        ReflectionTestUtils.setField(recruiterController, "userProfileRepository", userProfileRepository);
        ReflectionTestUtils.setField(recruiterController, "userProfilePrivacyRepository", privacyRepository);
        ReflectionTestUtils.setField(recruiterController, "userSkillRepository", userSkillRepository);
        ReflectionTestUtils.setField(recruiterController, "userExperienceRepository", experienceRepository);
        ReflectionTestUtils.setField(recruiterController, "companyMemberRepository", companyMemberRepository);

        // Search Filter Validator mock defaults
        when(searchFilterValidator.resolveSortDirection(any())).thenReturn(org.springframework.data.domain.Sort.Direction.DESC);
        when(searchFilterValidator.buildBoundedPageable(anyInt(), anyInt(), any(), any()))
                .thenReturn(org.springframework.data.domain.PageRequest.of(0, 10));

        // Setup Weights config
        when(completionConfig.getBasicProfile()).thenReturn(15);
        when(completionConfig.getCareerInformation()).thenReturn(10);
        when(completionConfig.getPrimarySkills()).thenReturn(10);
        when(completionConfig.getJobPreferences()).thenReturn(10);
        when(completionConfig.getExperience()).thenReturn(15);
        when(completionConfig.getEducation()).thenReturn(10);
        when(completionConfig.getProjects()).thenReturn(10);
        when(completionConfig.getResume()).thenReturn(15);
        when(completionConfig.getCertifications()).thenReturn(5);
        when(completionConfig.getProfessionalLinks()).thenReturn(5);

        // Candidate User
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .firstName("Arjun")
                .lastName("Verma")
                .role(Role.USER)
                .build();
        candidatePrincipal = UserPrincipal.create(candidateUser, Collections.emptyList());

        // Recruiter User
        recruiterUser = User.builder()
                .id(202L)
                .email("recruiter@techcorp.com")
                .firstName("Sarah")
                .lastName("Jenkins")
                .role(Role.RECRUITER)
                .build();
        recruiterPrincipal = UserPrincipal.create(recruiterUser, Collections.emptyList());
        when(userRepository.findByEmail(recruiterUser.getEmail())).thenReturn(Optional.of(recruiterUser));
        Company recruiterCompany = Company.builder().id(303L).name("Recruiter Test Company").build();
        when(companyMemberRepository.findByUserId(recruiterUser.getId())).thenReturn(List.of(
                CompanyMember.builder().id(302L).user(recruiterUser).company(recruiterCompany)
                        .role(CompanyRole.RECRUITER).build()));
        when(jobApplicationRepository.findRecruiterVisibleApplicationsForCandidate(101L, 303L))
                .thenReturn(Collections.emptyList());

        // Candidate Profile
        candidateProfile = UserProfile.builder()
                .id(301L)
                .user(candidateUser)
                .firstName("Arjun")
                .lastName("Verma")
                .city("Bengaluru")
                .country("India")
                .state("Karnataka")
                .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                .headline("Senior Java Engineer | Spring Cloud")
                .aboutSummary("Passionate backend engineer with 6+ years of microservices experience.")
                .phone("+919876543210")
                .customUrl("arjunverma")
                .websiteUrl("https://arjunverma.dev")
                .build();

        // Candidate Privacy (Default: Public & Recruiter signal enabled)
        candidatePrivacy = UserProfilePrivacy.builder()
                .id(401L)
                .user(candidateUser)
                .visibilityMode(ProfileVisibilityMode.PUBLIC)
                .recruiterSignal(true)
                .showEmail(true)
                .showPhone(true)
                .build();
    }

    // =========================================================================
    // 1. PROFILE COMPLETION ENGINE TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Profile Completion Calculation & Actionable Recommendations")
    class ProfileCompletionTests {

        @Test
        @DisplayName("Empty profile record returns 0% with missing section recommendations")
        void testEmptyProfileReturnsZeroPercent() {
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.empty());
            when(experienceProfileRepository.findByUserId(101L)).thenReturn(Optional.empty());
            when(userSkillRepository.findByUserIdAndPrimaryTrue(101L)).thenReturn(Collections.emptyList());
            when(jobPreferenceRepository.findByUserId(101L)).thenReturn(Optional.empty());
            when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(Collections.emptyList());
            when(educationRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(Collections.emptyList());
            when(projectRepository.findByUserIdOrderByIdDesc(101L)).thenReturn(Collections.emptyList());
            when(certificationRepository.findByUserIdOrderByIdDesc(101L)).thenReturn(Collections.emptyList());
            when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(Collections.emptyList());
            when(onboardingProgressRepository.findByUserId(101L)).thenReturn(Optional.empty());

            ProfileCompletionResponse response = completionService.calculateProfileCompletion(101L);

            assertThat(response).isNotNull();
            assertThat(response.getPercentage()).isEqualTo(0);
            assertThat(response.getProfileStrength()).isEqualTo("BEGINNER");
            assertThat(response.getCompletedSections()).isEqualTo(0);
            assertThat(response.getApplicableSections()).isEqualTo(10);
            assertThat(response.getMissingSections()).isNotEmpty();

            // Verify actionable codes exist
            List<String> codes = response.getMissingSections().stream()
                    .map(ProfileCompletionResponse.MissingSection::getCode)
                    .toList();
            assertThat(codes).contains("ADD_BASIC_PROFILE", "ADD_EXPERIENCE", "ADD_PRIMARY_SKILLS", "UPLOAD_RESUME");
        }

        @Test
        @DisplayName("Partial profile computes accurate weighted percentage")
        void testPartialProfileCalculation() {
            // Basic profile (15%) + Professional Links (5%) = 20%
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(candidateProfile));
            when(experienceProfileRepository.findByUserId(101L)).thenReturn(Optional.empty());
            when(userSkillRepository.findByUserIdAndPrimaryTrue(101L)).thenReturn(Collections.emptyList());
            when(jobPreferenceRepository.findByUserId(101L)).thenReturn(Optional.empty());
            when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(Collections.emptyList());
            when(educationRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(Collections.emptyList());
            when(projectRepository.findByUserIdOrderByIdDesc(101L)).thenReturn(Collections.emptyList());
            when(certificationRepository.findByUserIdOrderByIdDesc(101L)).thenReturn(Collections.emptyList());
            when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(Collections.emptyList());
            when(onboardingProgressRepository.findByUserId(101L)).thenReturn(Optional.empty());

            ProfileCompletionResponse response = completionService.calculateProfileCompletion(101L);

            assertThat(response.getPercentage()).isEqualTo(20);
            assertThat(response.getProfileStrength()).isEqualTo("BEGINNER");
            assertThat(response.getCompletedSections()).isEqualTo(2);
        }

        @Test
        @DisplayName("Full profile with all 10 categories yields 100% and zero missing sections")
        void testFullProfileYields100Percent() {
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(candidateProfile));
            when(experienceProfileRepository.findByUserId(101L)).thenReturn(Optional.of(
                    UserExperienceProfile.builder().id(1L).experienceLevel(ExperienceLevel.FIVE_TO_TEN_YEARS).currentCompany("Tech Corp").build()
            ));
            when(userSkillRepository.findByUserIdAndPrimaryTrue(101L)).thenReturn(List.of(
                    UserSkill.builder().skill(Skill.builder().name("Java").build()).primary(true).build(),
                    UserSkill.builder().skill(Skill.builder().name("Spring Boot").build()).primary(true).build(),
                    UserSkill.builder().skill(Skill.builder().name("PostgreSQL").build()).primary(true).build()
            ));
            when(jobPreferenceRepository.findByUserId(101L)).thenReturn(Optional.of(
                    UserJobPreference.builder()
                            .id(1L)
                            .jobCategory("Software Development")
                            .desiredJobTitles(Set.of("Senior Java Engineer", "Backend Lead"))
                            .workModes(Set.of("REMOTE", "HYBRID"))
                            .build()
            ));
            when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(
                    UserExperience.builder().id(1L).title("Senior Dev").companyName("Tech Corp").startYear(2020).build()
            ));
            when(educationRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(
                    UserEducation.builder().id(1L).school("National University").degree("B.Tech CS").startYear(2016).build()
            ));
            when(projectRepository.findByUserIdOrderByIdDesc(101L)).thenReturn(List.of(
                    UserProject.builder().id(1L).name("High-throughput Gateway").build()
            ));
            when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(
                    UserDocument.builder().id(1L).category("RESUME").build()
            ));
            when(certificationRepository.findByUserIdOrderByIdDesc(101L)).thenReturn(List.of(
                    UserCertification.builder().id(1L).name("AWS Certified Solutions Architect").build()
            ));
            when(onboardingProgressRepository.findByUserId(101L)).thenReturn(Optional.of(
                    UserOnboardingProgress.builder().status(OnboardingStatus.COMPLETED).build()
            ));

            ProfileCompletionResponse response = completionService.calculateProfileCompletion(101L);

            assertThat(response.getPercentage()).isEqualTo(100);
            assertThat(response.getProfileStrength()).isEqualTo("ALL_STAR");
            assertThat(response.getCompletedSections()).isEqualTo(10);
            assertThat(response.getMissingSections()).isEmpty();
        }

        @Test
        @DisplayName("Profile completion changes dynamically when experience and skills are added")
        void testCompletionUpdatesAfterAddingEntities() {
            // Initial state: only basic profile (15%) + links (5%) = 20%
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(candidateProfile));
            when(experienceProfileRepository.findByUserId(101L)).thenReturn(Optional.empty());
            when(userSkillRepository.findByUserIdAndPrimaryTrue(101L)).thenReturn(Collections.emptyList());
            when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(Collections.emptyList());

            ProfileCompletionResponse before = completionService.calculateProfileCompletion(101L);
            int initialPercent = before.getPercentage();
            assertThat(initialPercent).isEqualTo(20);

            // After adding Experience (+15%) and Skills (+10%)
            when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(
                    UserExperience.builder().id(1L).title("Lead Dev").companyName("InnovateTech").startYear(2021).build()
            ));
            when(userSkillRepository.findByUserIdAndPrimaryTrue(101L)).thenReturn(List.of(
                    UserSkill.builder().skill(Skill.builder().name("Java").build()).primary(true).build(),
                    UserSkill.builder().skill(Skill.builder().name("Spring Boot").build()).primary(true).build(),
                    UserSkill.builder().skill(Skill.builder().name("Docker").build()).primary(true).build()
            ));

            ProfileCompletionResponse after = completionService.calculateProfileCompletion(101L);

            assertThat(after.getPercentage()).isEqualTo(initialPercent + 25);
            assertThat(after.getCompletedSections()).isEqualTo(before.getCompletedSections() + 2);
        }

        @Test
        @DisplayName("ProfileController GET /api/profile/completion delegates to profileCompletionService")
        void testProfileControllerCompletionEndpoint() {
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(candidateProfile));

            ResponseEntity<ApiResponse<ProfileCompletionResponse>> response =
                    profileController.getMyProfileCompletion(candidatePrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getPercentage()).isGreaterThan(0);
        }
    }

    // =========================================================================
    // 2. PRIVACY-AWARE CANDIDATE DISCOVERY & SEARCH TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Recruiter Candidate Discovery & Search Controller Delegation")
    class CandidateDiscoveryPrivacyTests {

        @Test
        @DisplayName("CandidateDiscoveryController delegates discoverCandidates to CandidateDiscoveryService")
        void testCandidateDiscoveryControllerDelegation() {
            CandidateRecommendationDto recDto = CandidateRecommendationDto.builder()
                    .candidateId(101L)
                    .fullName("Arjun Verma")
                    .headline("Lead Java Engineer")
                    .location("Bengaluru, India")
                    .compatibilityScore(94.5)
                    .compatibilityLevel("EXCELLENT")
                    .matchedSkills(List.of("Java", "Spring Boot"))
                    .build();

            PageResponse<CandidateRecommendationDto> mockPage = PageResponse.of(
                    new PageImpl<>(List.of(recDto))
            );

            when(candidateDiscoveryService.discoverCandidates(eq(recruiterPrincipal), any(CandidateDiscoveryFilterRequest.class), any(Pageable.class)))
                    .thenReturn(mockPage);

            ResponseEntity<ApiResponse<PageResponse<CandidateRecommendationDto>>> response =
                    discoveryController.discoverCandidates(
                            recruiterPrincipal,
                            null,
                            List.of("Java", "Spring Boot"),
                            null, null, "Bengaluru", "REMOTE", null, null, null, "Java",
                            "COMPATIBILITY", "DESC", 0, 10
                    );

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            CandidateRecommendationDto returnedCandidate = response.getBody().getData().getContent().get(0);
            assertThat(returnedCandidate.getCandidateId()).isEqualTo(101L);
            assertThat(returnedCandidate.getFullName()).isEqualTo("Arjun Verma");
            assertThat(returnedCandidate.getMatchedSkills()).contains("Java", "Spring Boot");
        }

        @Test
        @DisplayName("CandidateDiscoveryController handles empty results gracefully")
        void testCandidateDiscoveryEmptyResults() {
            PageResponse<CandidateRecommendationDto> emptyPage = PageResponse.of(
                    new PageImpl<>(Collections.emptyList())
            );

            when(candidateDiscoveryService.discoverCandidates(eq(recruiterPrincipal), any(CandidateDiscoveryFilterRequest.class), any(Pageable.class)))
                    .thenReturn(emptyPage);

            ResponseEntity<ApiResponse<PageResponse<CandidateRecommendationDto>>> response =
                    discoveryController.discoverCandidates(
                            recruiterPrincipal,
                            null, null, null, null, null, null, null, null, null, null,
                            "COMPATIBILITY", "DESC", 0, 10
                    );

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getContent()).isEmpty();
        }
    }

    // =========================================================================
    // 3. RECRUITER CONTROLLER & CONTACT PRIVACY REDACTION TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Recruiter Controller & Contact Data Redaction")
    class RecruiterControllerTests {

        @Test
        @DisplayName("Recruiter candidate detail redacts email and phone when showEmail/showPhone are false")
        void testContactInfoRedactedWhenPrivacyRequires() {
            candidatePrivacy.setVisibilityMode(ProfileVisibilityMode.PUBLIC);
            candidatePrivacy.setRecruiterSignal(true);
            candidatePrivacy.setShowEmail(false);
            candidatePrivacy.setShowPhone(false);

            when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
            when(privacyRepository.findByUserId(101L)).thenReturn(Optional.of(candidatePrivacy));
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(candidateProfile));
            when(userSkillRepository.findByUserIdWithSkill(101L)).thenReturn(List.of(
                    UserSkill.builder().skill(Skill.builder().name("Java").build()).build()
            ));
            when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(Collections.emptyList());

            ResponseEntity<ApiResponse<Map<String, Object>>> response =
                    recruiterController.getCandidateProfileForRecruiter(101L, recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            Map<String, Object> data = response.getBody().getData();
            assertThat(data).isNotNull();

            // Contact details must be explicitly redacted
            assertThat((String) data.get("email")).isEqualTo("[Contact hidden by candidate]");
            assertThat((String) data.get("phone")).isEqualTo("[Phone hidden by candidate]");
            assertThat((String) data.get("title")).isEqualTo(candidateProfile.getHeadline());
        }

        @Test
        @DisplayName("Recruiter candidate detail displays contact info when permitted by candidate")
        void testContactInfoVisibleWhenAllowed() {
            candidatePrivacy.setVisibilityMode(ProfileVisibilityMode.PUBLIC);
            candidatePrivacy.setRecruiterSignal(true);
            candidatePrivacy.setShowEmail(true);
            candidatePrivacy.setShowPhone(true);

            when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
            when(privacyRepository.findByUserId(101L)).thenReturn(Optional.of(candidatePrivacy));
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(candidateProfile));

            ResponseEntity<ApiResponse<Map<String, Object>>> response =
                    recruiterController.getCandidateProfileForRecruiter(101L, recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            Map<String, Object> data = response.getBody().getData();
            assertThat((String) data.get("email")).isEqualTo("candidate@example.com");
            assertThat((String) data.get("phone")).isEqualTo("+919876543210");
        }

        @Test
        @DisplayName("Recruiter candidate detail rejects access if profile is PRIVATE")
        void testRecruiterDetailRejectsPrivateCandidate() {
            candidatePrivacy.setVisibilityMode(ProfileVisibilityMode.PRIVATE);

            when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
            when(privacyRepository.findByUserId(101L)).thenReturn(Optional.of(candidatePrivacy));

            assertThrows(ResourceNotFoundException.class, () -> {
                recruiterController.getCandidateProfileForRecruiter(101L, recruiterPrincipal);
            });
        }

        @Test
        @DisplayName("Recruiter candidate detail rejects access if candidate disabled recruiterSignal")
        void testRecruiterDetailRejectsDisabledRecruiterSignal() {
            candidatePrivacy.setVisibilityMode(ProfileVisibilityMode.PUBLIC);
            candidatePrivacy.setRecruiterSignal(false);

            when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
            when(privacyRepository.findByUserId(101L)).thenReturn(Optional.of(candidatePrivacy));

            assertThrows(ResourceNotFoundException.class, () -> {
                recruiterController.getCandidateProfileForRecruiter(101L, recruiterPrincipal);
            });
        }
    }
}
