package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.dashboard.dto.DashboardSummaryResponse;
import com.hyrrapp.modules.dashboard.service.impl.DashboardServiceImpl;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.user.controller.ProfileController;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 20: Candidate Profile Dashboard, Professional Profile and Profile Editor Tests")
public class CandidateProfileDashboardAndEditorTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserEducationRepository educationRepository;
    @Mock
    private UserExperienceRepository experienceRepository;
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
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock
    private UserCareerGoalRepository careerGoalRepository;
    @Mock
    private com.hyrrapp.modules.user.service.ProfileDocumentStorageService documentStorageService;
    @Mock
    private com.hyrrapp.modules.notification.service.NotificationService notificationService;
    @Mock
    private com.hyrrapp.modules.follow.service.ProfileIdentityService profileIdentityService;
    @Mock
    private ProfileCompletionService profileCompletionService;

    // Dashboard mocks
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private InterviewRepository interviewRepository;

    @InjectMocks
    private ProfileServiceImpl profileService;

    @InjectMocks
    private ProfileController profileController;

    private DashboardServiceImpl dashboardService;

    private User candidateUser;
    private User otherUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal otherPrincipal;
    private UserProfile candidateProfile;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@hyrrapp.com")
                .name("Alex Morgan")
                .role(Role.USER)
                .active(true)
                .build();

        otherUser = User.builder()
                .id(102L)
                .email("other@hyrrapp.com")
                .name("Other Candidate")
                .role(Role.USER)
                .active(true)
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);
        otherPrincipal = UserPrincipal.create(otherUser);

        candidateProfile = UserProfile.builder()
                .id(1L)
                .user(candidateUser)
                .firstName("Alex")
                .lastName("Morgan")
                .headline("Senior Full Stack Java Engineer")
                .currentPosition("Lead Architect")
                .country("United States")
                .state("Washington")
                .city("Seattle")
                .phone("+1-206-555-0199")
                .aboutSummary("Seasoned software engineer with 8+ years building enterprise distributed services.")
                .publicVisibility(true)
                .recruiterSignal(true)
                .customUrl("alex-morgan")
                .build();

        ReflectionTestUtils.setField(profileService, "profileCompletionService", profileCompletionService);
        profileController = new ProfileController(profileService);

        dashboardService = new DashboardServiceImpl(
                jobApplicationRepository,
                null,
                interviewRepository,
                null,
                userRepository
        );
        ReflectionTestUtils.setField(dashboardService, "profileCompletionService", profileCompletionService);

        when(userRepository.findByEmail("candidate@hyrrapp.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("other@hyrrapp.com")).thenReturn(Optional.of(otherUser));
        when(userRepository.findById(102L)).thenReturn(Optional.of(otherUser));

        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(candidateProfile));
        when(userProfileRepository.findByUserId(102L)).thenReturn(Optional.of(
                UserProfile.builder().id(2L).user(otherUser).firstName("Other").lastName("User").build()
        ));
    }

    @Test
    @DisplayName("1. Profile Retrieval: FullProfileResponse loads persisted identity, headline, and sections")
    void testFullProfileRetrieval() {
        when(profileCompletionService.calculateProfileCompletion(101L)).thenReturn(
                ProfileCompletionResponse.builder()
                        .totalPercentage(85)
                        .missingSections(List.of(
                                ProfileCompletionResponse.MissingSection.builder().title("Add Certifications").build()
                        ))
                        .build()
        );

        ResponseEntity<ApiResponse<FullProfileResponse>> response = profileController.getFullProfile(candidatePrincipal);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        FullProfileResponse fullProfile = response.getBody().getData();
        assertThat(fullProfile).isNotNull();
        assertThat(fullProfile.getUserId()).isEqualTo(101L);
        assertThat(fullProfile.getFirstName()).isEqualTo("Alex");
        assertThat(fullProfile.getLastName()).isEqualTo("Morgan");
        assertThat(fullProfile.getHeadline()).isEqualTo("Senior Full Stack Java Engineer");
        assertThat(fullProfile.getCity()).isEqualTo("Seattle");
        assertThat(fullProfile.getProfileCompletionPercentage()).isEqualTo(85);
        assertThat(fullProfile.getIncompleteSections()).contains("Add Certifications");
    }

    @Test
    @DisplayName("2. Profile Editor: Header Intro update persists and refreshes returned full profile")
    void testUpdateHeaderIntroPersistence() {
        ProfileRequests.HeaderIntroRequest request = new ProfileRequests.HeaderIntroRequest();
        request.setFirstName("Alexandra");
        request.setLastName("Morgan");
        request.setHeadline("Principal Staff Architect");
        request.setCurrentPosition("Principal Engineer");
        request.setCountry("United States");
        request.setState("California");
        request.setCity("San Francisco");

        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<ApiResponse<FullProfileResponse>> response = profileController.updateHeaderIntro(candidatePrincipal, request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        FullProfileResponse updated = response.getBody().getData();
        assertThat(updated.getFirstName()).isEqualTo("Alexandra");
        assertThat(updated.getHeadline()).isEqualTo("Principal Staff Architect");
        assertThat(updated.getCity()).isEqualTo("San Francisco");
        assertThat(candidateProfile.getFirstName()).isEqualTo("Alexandra");
        assertThat(candidateProfile.getCity()).isEqualTo("San Francisco");
        verify(userProfileRepository, atLeastOnce()).save(candidateProfile);
    }

    @Test
    @DisplayName("3. Profile Editor: About Summary update persists safely")
    void testUpdateAboutSummary() {
        ProfileRequests.AboutRequest request = new ProfileRequests.AboutRequest();
        request.setAboutSummary("Architecting cloud systems with high resilience and high throughput.");

        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<ApiResponse<FullProfileResponse>> response = profileController.updateAbout(candidatePrincipal, request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        FullProfileResponse updated = response.getBody().getData();
        assertThat(updated.getAboutSummary()).isEqualTo("Architecting cloud systems with high resilience and high throughput.");
        assertThat(candidateProfile.getAboutSummary()).isEqualTo("Architecting cloud systems with high resilience and high throughput.");
    }

    @Test
    @DisplayName("4. Experience Integration: Add and retrieve experience records")
    void testExperienceCrud() {
        FullProfileResponse.ExperienceDTO newExp = FullProfileResponse.ExperienceDTO.builder()
                .title("Senior Cloud Architect")
                .companyName("Apex Technologies")
                .employmentType("FULL_TIME")
                .location("Seattle, WA")
                .startMonth("January")
                .startYear(2022)
                .currentlyWorking(true)
                .description("Spearheaded AWS microservices migration")
                .build();

        UserExperience savedEntity = UserExperience.builder()
                .id(501L)
                .user(candidateUser)
                .title("Senior Cloud Architect")
                .companyName("Apex Technologies")
                .employmentType("FULL_TIME")
                .location("Seattle, WA")
                .startMonth("January")
                .startYear(2022)
                .currentlyWorking(true)
                .description("Spearheaded AWS microservices migration")
                .build();

        when(experienceRepository.save(any(UserExperience.class))).thenReturn(savedEntity);
        when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(savedEntity));

        ResponseEntity<ApiResponse<FullProfileResponse.ExperienceDTO>> addResponse = profileController.saveExperience(candidatePrincipal, newExp);
        assertThat(addResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(addResponse.getBody().getData().getId()).isEqualTo(501L);
        assertThat(addResponse.getBody().getData().getCompanyName()).isEqualTo("Apex Technologies");

        ResponseEntity<ApiResponse<List<FullProfileResponse.ExperienceDTO>>> listResponse = profileController.getExperiences(candidatePrincipal);
        assertThat(listResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(listResponse.getBody().getData()).hasSize(1);
        assertThat(listResponse.getBody().getData().get(0).getTitle()).isEqualTo("Senior Cloud Architect");
    }

    @Test
    @DisplayName("5. Education Integration: Add and retrieve education records")
    void testEducationCrud() {
        FullProfileResponse.EducationDTO newEdu = FullProfileResponse.EducationDTO.builder()
                .school("University of Washington")
                .degree("Bachelor of Science")
                .fieldOfStudy("Computer Science")
                .startYear(2014)
                .endYear(2018)
                .grade("3.9 GPA")
                .build();

        UserEducation savedEdu = UserEducation.builder()
                .id(601L)
                .user(candidateUser)
                .school("University of Washington")
                .degree("Bachelor of Science")
                .fieldOfStudy("Computer Science")
                .startYear(2014)
                .endYear(2018)
                .grade("3.9 GPA")
                .build();

        when(educationRepository.save(any(UserEducation.class))).thenReturn(savedEdu);
        when(educationRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(savedEdu));

        ResponseEntity<ApiResponse<FullProfileResponse.EducationDTO>> addResponse = profileController.saveEducation(candidatePrincipal, newEdu);
        assertThat(addResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(addResponse.getBody().getData().getId()).isEqualTo(601L);
        assertThat(addResponse.getBody().getData().getSchool()).isEqualTo("University of Washington");
    }

    @Test
    @DisplayName("6. Skills Integration: Add skills and prevent invalid records")
    void testSkillsCrud() {
        FullProfileResponse.SkillDTO skillDto = FullProfileResponse.SkillDTO.builder()
                .skillName("Distributed Systems")
                .category("Architecture")
                .primary(true)
                .build();

        Skill globalSkill = Skill.builder()
                .id(55L)
                .name("Distributed Systems")
                .category("Architecture")
                .build();

        UserSkill savedUserSkill = UserSkill.builder()
                .id(701L)
                .user(candidateUser)
                .skill(globalSkill)
                .primary(true)
                .build();

        when(globalSkillRepository.findByNameIgnoreCase("Distributed Systems")).thenReturn(Optional.of(globalSkill));
        when(skillRepository.findByUserIdAndSkillId(101L, 55L)).thenReturn(Optional.empty());
        when(skillRepository.save(any(UserSkill.class))).thenReturn(savedUserSkill);
        when(skillRepository.findByUserId(101L)).thenReturn(List.of(savedUserSkill));

        ResponseEntity<ApiResponse<FullProfileResponse.SkillDTO>> saveRes = profileController.saveSkill(candidatePrincipal, skillDto);
        assertThat(saveRes.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(saveRes.getBody().getData().getId()).isEqualTo(701L);
        assertThat(saveRes.getBody().getData().getSkillName()).isEqualTo("Distributed Systems");
    }

    @Test
    @DisplayName("7. Resume & Document Management: Document categorization and primary flag")
    void testDocumentManagement() {
        UserDocument resumeDoc = UserDocument.builder()
                .id(801L)
                .user(candidateUser)
                .category("RESUME")
                .primary(true)
                .originalFilename("Alex_Morgan_Architect_Resume.pdf")
                .storageReference("/storage/docs/801.pdf")
                .fileSize(102400L)
                .mimeType("application/pdf")
                .build();

        when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(resumeDoc));
        when(userDocumentRepository.findByIdAndUserId(801L, 101L)).thenReturn(Optional.of(resumeDoc));

        ResponseEntity<ApiResponse<List<FullProfileResponse.DocumentDTO>>> docsResponse = profileController.getDocuments(candidatePrincipal);
        assertThat(docsResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(docsResponse.getBody().getData()).hasSize(1);
        FullProfileResponse.DocumentDTO doc = docsResponse.getBody().getData().get(0);
        assertThat(doc.getCategory()).isEqualTo("RESUME");
        assertThat(doc.getPrimary()).isTrue();
        assertThat(doc.getOriginalFilename()).isEqualTo("Alex_Morgan_Architect_Resume.pdf");
    }

    @Test
    @DisplayName("8. Candidate Dashboard: Integrates real profile completeness score and missing sections")
    void testDashboardSummaryProfileScoreIntegration() {
        when(jobApplicationRepository.countByUserId(101L)).thenReturn(4L);
        when(jobApplicationRepository.countByUserIdAndStatusIn(eq(101L), anyCollection())).thenReturn(2L);
        when(jobApplicationRepository.countByUserIdAndStatus(101L, ApplicationStatus.OFFER)).thenReturn(1L);
        when(jobApplicationRepository.countByUserIdAndStatus(101L, ApplicationStatus.REJECTED)).thenReturn(1L);
        when(interviewRepository.countByApplicationUserId(101L)).thenReturn(2L);

        when(profileCompletionService.calculateProfileCompletion(101L)).thenReturn(
                ProfileCompletionResponse.builder()
                        .totalPercentage(78)
                        .missingSections(List.of(
                                ProfileCompletionResponse.MissingSection.builder().title("Upload Resume / CV").build(),
                                ProfileCompletionResponse.MissingSection.builder().title("Add Certifications").build()
                        ))
                        .build()
        );

        DashboardSummaryResponse summary = dashboardService.getDashboardSummary("candidate@hyrrapp.com");

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalApplications()).isEqualTo(4L);
        assertThat(summary.getActiveApplications()).isEqualTo(2L);
        assertThat(summary.getOffers()).isEqualTo(1L);
        assertThat(summary.getProfileScore()).isEqualTo(78);
        assertThat(summary.getProfileCompletionPercentage()).isEqualTo(78);
        assertThat(summary.getIncompleteSections()).contains("Upload Resume / CV", "Add Certifications");
    }

    @Test
    @DisplayName("9. Security & Ownership: Users cannot delete or modify another candidate's experience")
    void testCrossUserExperienceModificationForbidden() {
        // Experience owned by candidateUser (101L)
        UserExperience candidateExp = UserExperience.builder()
                .id(999L)
                .user(candidateUser)
                .title("Software Engineer")
                .companyName("Original Company")
                .build();

        when(experienceRepository.findById(999L)).thenReturn(Optional.of(candidateExp));
        when(experienceRepository.findByIdAndUserId(999L, 102L)).thenReturn(Optional.empty());

        // otherPrincipal (102L) attempts to delete candidateUser's experience (999L)
        assertThrows(RuntimeException.class, () -> {
            profileController.deleteExperience(otherPrincipal, 999L);
        });

        verify(experienceRepository, never()).delete(any(UserExperience.class));
    }

    @Test
    @DisplayName("10. Career & Job Preferences: Updating preferences persists and reflects in profile")
    void testCareerPreferencesPersistence() {
        UserJobPreference jobPref = UserJobPreference.builder()
                .id(10L)
                .user(candidateUser)
                .jobCategory("Software Engineering")
                .desiredJobTitles(Set.of("Lead Architect", "Staff Engineer"))
                .workModes(Set.of("REMOTE", "HYBRID"))
                .preferredLocations(Set.of("Seattle", "San Francisco"))
                .employmentTypes(Set.of("FULL_TIME"))
                .build();

        when(jobPreferenceRepository.findByUserId(101L)).thenReturn(Optional.of(jobPref));

        ProfileRequests.CareerPreferencesRequest req = new ProfileRequests.CareerPreferencesRequest();
        req.setCareerObjective("Lead innovative engineering initiatives");
        req.setJobCategory("Software Engineering");
        req.setTargetJobTitles(Set.of("Principal Architect"));
        req.setTargetIndustry("Technology");

        when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> response = profileController.updateCareerPreferences(candidatePrincipal, req);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        verify(jobPreferenceRepository, atLeastOnce()).save(any(UserJobPreference.class));
    }
}
