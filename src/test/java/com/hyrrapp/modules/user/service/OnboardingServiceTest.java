package com.hyrrapp.modules.user.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.dto.onboarding.*;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.impl.OnboardingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OnboardingServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserExperienceProfileRepository experienceProfileRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;

    @Mock
    private UserCareerGoalRepository careerGoalRepository;

    @Mock
    private UserOnboardingProgressRepository onboardingProgressRepository;

    @Mock
    private ProfileCompletionService profileCompletionService;

    @InjectMocks
    private OnboardingServiceImpl onboardingService;

    private User sampleUser;
    private UserOnboardingProgress initialProgress;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .email("alex.candidate@example.com")
                .firstName("Alex")
                .lastName("Morgan")
                .name("Alex Morgan")
                .role(Role.USER)
                .build();

        initialProgress = UserOnboardingProgress.builder()
                .id(100L)
                .user(sampleUser)
                .status(OnboardingStatus.NOT_STARTED)
                .currentStep(1)
                .completedSteps("")
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(profileCompletionService.getCompletionPercentage(1L)).thenReturn(48);
    }

    @Test
    @DisplayName("getOnboardingStatus returns existing progress when present")
    void testGetOnboardingStatus_ExistingProgress() {
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(initialProgress));

        OnboardingStatusResponse response = onboardingService.getOnboardingStatus(1L);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(OnboardingStatus.NOT_STARTED);
        assertThat(response.getCurrentStep()).isEqualTo(1);
        assertThat(response.isCompleted()).isFalse();
    }

    @Test
    @DisplayName("getOnboardingStatus initializes NOT_STARTED when progress record missing")
    void testGetOnboardingStatus_CreatesProgressIfMissing() {
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(onboardingProgressRepository.save(any(UserOnboardingProgress.class))).thenAnswer(i -> i.getArgument(0));

        OnboardingStatusResponse response = onboardingService.getOnboardingStatus(1L);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(OnboardingStatus.NOT_STARTED);
        assertThat(response.getCurrentStep()).isEqualTo(1);
        verify(onboardingProgressRepository).save(any(UserOnboardingProgress.class));
    }

    @Test
    @DisplayName("saveAboutYou updates profile and advances progress to step 2")
    void testSaveAboutYou_Success() {
        when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(i -> i.getArgument(0));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(initialProgress));
        when(onboardingProgressRepository.save(any(UserOnboardingProgress.class))).thenAnswer(i -> i.getArgument(0));

        SaveAboutYouRequest request = SaveAboutYouRequest.builder()
                .firstName("Alexandra")
                .lastName("Morgan")
                .country("India")
                .state("Karnataka")
                .city("Bangalore")
                .currentStatus("WORKING_PROFESSIONAL")
                .headline("Java Backend Engineer | Spring Boot")
                .build();

        OnboardingStatusResponse response = onboardingService.saveAboutYou(1L, request);

        assertThat(response).isNotNull();
        assertThat(response.getCurrentStep()).isEqualTo(2);
        assertThat(response.getCompletedSteps()).contains("ABOUT_YOU");
        assertThat(response.getStatus()).isEqualTo(OnboardingStatus.IN_PROGRESS);

        verify(userProfileRepository).save(argThat(p ->
                p.getFirstName().equals("Alexandra") &&
                p.getCurrentStatus() == UserStatus.WORKING_PROFESSIONAL &&
                p.getCity().equals("Bangalore")
        ));
        verify(userRepository).save(argThat(u -> u.getFirstName().equals("Alexandra")));
    }

    @Test
    @DisplayName("saveAboutYou throws BadRequestException when required fields are missing")
    void testSaveAboutYou_ValidationFailure() {
        SaveAboutYouRequest request = SaveAboutYouRequest.builder()
                .firstName("")
                .lastName("Morgan")
                .country("India")
                .state("Karnataka")
                .city("Bangalore")
                .currentStatus("FRESHER")
                .build();

        assertThatThrownBy(() -> onboardingService.saveAboutYou(1L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("First name is required");
    }

    @Test
    @DisplayName("saveExperience handles student and fresher without requiring company or title")
    void testSaveExperience_StudentFresher() {
        when(experienceProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(experienceProfileRepository.save(any(UserExperienceProfile.class))).thenAnswer(i -> i.getArgument(0));
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(initialProgress));
        when(onboardingProgressRepository.save(any(UserOnboardingProgress.class))).thenAnswer(i -> i.getArgument(0));

        SaveExperienceRequest request = SaveExperienceRequest.builder()
                .experienceLevel("STUDENT")
                .currentCompany("Should be ignored")
                .currentJobTitle("Should be ignored")
                .build();

        OnboardingStatusResponse response = onboardingService.saveExperience(1L, request);

        assertThat(response).isNotNull();
        assertThat(response.getCurrentStep()).isEqualTo(3);
        assertThat(response.getCompletedSteps()).contains("EXPERIENCE");

        verify(experienceProfileRepository).save(argThat(exp ->
                exp.getExperienceLevel() == ExperienceLevel.STUDENT &&
                exp.getCurrentCompany() == null &&
                exp.getCurrentJobTitle() == null &&
                exp.getYearsOfExperience().equals(BigDecimal.ZERO)
        ));
    }

    @Test
    @DisplayName("saveExperience preserves company and job title for experienced professionals")
    void testSaveExperience_WorkingProfessional() {
        when(experienceProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(experienceProfileRepository.save(any(UserExperienceProfile.class))).thenAnswer(i -> i.getArgument(0));
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(initialProgress));
        when(onboardingProgressRepository.save(any(UserOnboardingProgress.class))).thenAnswer(i -> i.getArgument(0));

        SaveExperienceRequest request = SaveExperienceRequest.builder()
                .experienceLevel("THREE_TO_FIVE_YEARS")
                .currentCompany("Fintech Corp")
                .currentJobTitle("Senior Backend Engineer")
                .yearsOfExperience(new BigDecimal("4.5"))
                .build();

        OnboardingStatusResponse response = onboardingService.saveExperience(1L, request);

        assertThat(response).isNotNull();
        verify(experienceProfileRepository).save(argThat(exp ->
                exp.getExperienceLevel() == ExperienceLevel.THREE_TO_FIVE_YEARS &&
                "Fintech Corp".equals(exp.getCurrentCompany()) &&
                "Senior Backend Engineer".equals(exp.getCurrentJobTitle()) &&
                new BigDecimal("4.5").equals(exp.getYearsOfExperience())
        ));
    }

    @Test
    @DisplayName("saveSkills deduplicates skills and creates new skill catalogue entries if missing")
    void testSaveSkills_DeduplicationAndCatalogueCreation() {
        when(userSkillRepository.findByUserId(1L)).thenReturn(Collections.emptyList());

        Skill javaSkill = Skill.builder().id(10L).name("Java").category("Backend").build();
        when(skillRepository.findByNameIgnoreCase("Java")).thenReturn(Optional.of(javaSkill));
        when(skillRepository.findByNameIgnoreCase("Spring Boot")).thenReturn(Optional.empty());
        when(skillRepository.save(any(Skill.class))).thenAnswer(i -> i.getArgument(0));

        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(initialProgress));
        when(onboardingProgressRepository.save(any(UserOnboardingProgress.class))).thenAnswer(i -> i.getArgument(0));

        SaveSkillsRequest request = SaveSkillsRequest.builder()
                .skills(List.of("Java", "java", "JAVA", "Spring Boot"))
                .build();

        OnboardingStatusResponse response = onboardingService.saveSkills(1L, request);

        assertThat(response).isNotNull();
        assertThat(response.getCurrentStep()).isEqualTo(4);
        assertThat(response.getCompletedSteps()).contains("PRIMARY_SKILLS");

        // Verify only 2 distinct skills saved
        verify(userSkillRepository, times(2)).save(any(UserSkill.class));
    }

    @Test
    @DisplayName("saveSkills rejects empty skill list")
    void testSaveSkills_EmptyListFails() {
        SaveSkillsRequest request = SaveSkillsRequest.builder()
                .skills(Collections.emptyList())
                .build();

        assertThatThrownBy(() -> onboardingService.saveSkills(1L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("At least one primary skill must be selected");
    }

    @Test
    @DisplayName("saveJobPreferences validates salary min cannot exceed max and negative salaries")
    void testSaveJobPreferences_SalaryValidation() {
        SaveJobPreferencesRequest invalidMinMax = SaveJobPreferencesRequest.builder()
                .desiredJobTitles(List.of("Software Engineer"))
                .jobCategory("Software Development")
                .workModes(List.of("REMOTE"))
                .preferredLocations(List.of("Bangalore"))
                .employmentTypes(List.of("FULL_TIME"))
                .salaryMin(new BigDecimal("1500000"))
                .salaryMax(new BigDecimal("1000000"))
                .salaryCurrency("INR")
                .preferNotToSpecifySalary(false)
                .build();

        assertThatThrownBy(() -> onboardingService.saveJobPreferences(1L, invalidMinMax))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Minimum salary cannot exceed maximum salary");

        SaveJobPreferencesRequest negativeSalary = SaveJobPreferencesRequest.builder()
                .desiredJobTitles(List.of("Software Engineer"))
                .jobCategory("Software Development")
                .workModes(List.of("REMOTE"))
                .preferredLocations(List.of("Bangalore"))
                .employmentTypes(List.of("FULL_TIME"))
                .salaryMin(new BigDecimal("-5000"))
                .preferNotToSpecifySalary(false)
                .build();

        assertThatThrownBy(() -> onboardingService.saveJobPreferences(1L, negativeSalary))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Minimum salary cannot be negative");
    }

    @Test
    @DisplayName("saveJobPreferences succeeds when preferNotToSpecifySalary is true")
    void testSaveJobPreferences_PreferNotToSpecify() {
        when(jobPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(i -> i.getArgument(0));
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(initialProgress));
        when(onboardingProgressRepository.save(any(UserOnboardingProgress.class))).thenAnswer(i -> i.getArgument(0));

        SaveJobPreferencesRequest request = SaveJobPreferencesRequest.builder()
                .desiredJobTitles(List.of("Backend Developer", "Java Engineer"))
                .jobCategory("Software Development")
                .workModes(List.of("REMOTE", "HYBRID"))
                .preferredLocations(List.of("Bangalore", "Hyderabad"))
                .employmentTypes(List.of("FULL_TIME"))
                .preferNotToSpecifySalary(true)
                .build();

        OnboardingStatusResponse response = onboardingService.saveJobPreferences(1L, request);

        assertThat(response).isNotNull();
        assertThat(response.getCurrentStep()).isEqualTo(5);
        verify(jobPreferenceRepository).save(argThat(jp ->
                jp.isPreferNotToSpecifySalary() &&
                jp.getSalaryMin() == null &&
                jp.getSalaryMax() == null
        ));
    }

    @Test
    @DisplayName("saveCareerGoals persists goals and deduplicates entries")
    void testSaveCareerGoals_Success() {
        when(careerGoalRepository.findByUserId(1L)).thenReturn(Collections.emptyList());
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(initialProgress));
        when(onboardingProgressRepository.save(any(UserOnboardingProgress.class))).thenAnswer(i -> i.getArgument(0));

        SaveCareerGoalsRequest request = SaveCareerGoalsRequest.builder()
                .goals(List.of("FIND_FIRST_JOB", "FIND_REMOTE_OPPORTUNITIES", "FIND_FIRST_JOB"))
                .build();

        OnboardingStatusResponse response = onboardingService.saveCareerGoals(1L, request);

        assertThat(response).isNotNull();
        assertThat(response.getCompletedSteps()).contains("CAREER_GOALS");
        verify(careerGoalRepository, times(2)).save(any(UserCareerGoal.class));
    }

    @Test
    @DisplayName("completeOnboarding throws BadRequestException when required steps are missing")
    void testCompleteOnboarding_IncompleteFails() {
        when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.empty()); // Missing step 1

        assertThatThrownBy(() -> onboardingService.completeOnboarding(1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Step 1 (About You) has not been completed");
    }

    @Test
    @DisplayName("completeOnboarding marks onboarding COMPLETED when all 5 steps are present")
    void testCompleteOnboarding_Success() {
        UserProfile profile = UserProfile.builder()
                .user(sampleUser)
                .firstName("Alex")
                .lastName("Morgan")
                .country("India")
                .city("Bangalore")
                .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                .build();
        when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.of(profile));

        UserExperienceProfile exp = UserExperienceProfile.builder()
                .user(sampleUser)
                .experienceLevel(ExperienceLevel.THREE_TO_FIVE_YEARS)
                .build();
        when(experienceProfileRepository.findByUserId(1L)).thenReturn(Optional.of(exp));

        UserSkill skill = UserSkill.builder().user(sampleUser).primary(true).build();
        when(userSkillRepository.findByUserIdAndPrimaryTrue(1L)).thenReturn(List.of(skill));

        UserJobPreference jobPref = UserJobPreference.builder()
                .user(sampleUser)
                .jobCategory("Software Development")
                .desiredJobTitles(Set.of("Backend Developer"))
                .workModes(Set.of("REMOTE"))
                .preferredLocations(Set.of("Bangalore"))
                .employmentTypes(Set.of("FULL_TIME"))
                .build();
        when(jobPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(jobPref));

        UserCareerGoal goal = UserCareerGoal.builder().user(sampleUser).goal("FIND_A_BETTER_JOB").build();
        when(careerGoalRepository.findByUserId(1L)).thenReturn(List.of(goal));

        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(initialProgress));
        when(onboardingProgressRepository.save(any(UserOnboardingProgress.class))).thenAnswer(i -> i.getArgument(0));

        OnboardingStatusResponse response = onboardingService.completeOnboarding(1L);

        assertThat(response).isNotNull();
        assertThat(response.isCompleted()).isTrue();
        assertThat(response.getStatus()).isEqualTo(OnboardingStatus.COMPLETED);

        verify(onboardingProgressRepository).save(argThat(prog ->
                prog.getStatus() == OnboardingStatus.COMPLETED &&
                prog.getCompletedAt() != null
        ));
    }
}
