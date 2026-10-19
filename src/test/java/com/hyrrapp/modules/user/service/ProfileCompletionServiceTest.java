package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.user.config.ProfileCompletionConfig;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.impl.ProfileCompletionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProfileCompletionServiceTest {

    @Spy
    private ProfileCompletionConfig config = new ProfileCompletionConfig();

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserExperienceProfileRepository experienceProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;

    @Mock
    private UserCareerGoalRepository careerGoalRepository;

    @Mock
    private UserOnboardingProgressRepository onboardingProgressRepository;

    @Mock
    private UserExperienceRepository experienceRepository;

    @Mock
    private UserEducationRepository educationRepository;

    @Mock
    private UserProjectRepository projectRepository;

    @Mock
    private UserCertificationRepository certificationRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @InjectMocks
    private ProfileCompletionServiceImpl profileCompletionService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();
    }

    @Test
    @DisplayName("calculateProfileCompletion returns 0% for brand new un-onboarded user")
    void testCalculate_EmptyUser() {
        when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(experienceProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(userSkillRepository.findByUserIdAndPrimaryTrue(1L)).thenReturn(List.of());
        when(jobPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.empty());

        ProfileCompletionResponse response = profileCompletionService.calculateProfileCompletion(1L);

        assertThat(response).isNotNull();
        assertThat(response.getPercentage()).isZero();
        assertThat(response.isFoundationComplete()).isFalse();
        assertThat(response.getMissingSections()).isNotEmpty();
        assertThat(response.getMissingSections()).anyMatch(ms -> "BASIC_PROFILE".equals(ms.getKey()));
    }

    @Test
    @DisplayName("calculateProfileCompletion yields ~47-50% foundation score for onboarded user with remaining sections identified")
    void testCalculate_OnboardedUser() {
        // Step 1: Basic Profile completed
        UserProfile profile = UserProfile.builder()
                .user(sampleUser)
                .firstName("John")
                .lastName("Doe")
                .country("India")
                .state("Telangana")
                .city("Hyderabad")
                .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                .headline("Full Stack Java Engineer")
                .build();
        when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.of(profile));

        // Step 2: Experience level set
        UserExperienceProfile exp = UserExperienceProfile.builder()
                .user(sampleUser)
                .experienceLevel(ExperienceLevel.THREE_TO_FIVE_YEARS)
                .currentCompany("Tech Global")
                .currentJobTitle("Software Engineer")
                .yearsOfExperience(new BigDecimal("3.5"))
                .build();
        when(experienceProfileRepository.findByUserId(1L)).thenReturn(Optional.of(exp));

        // Step 3: 4 skills selected
        Skill java = Skill.builder().name("Java").build();
        Skill spring = Skill.builder().name("Spring Boot").build();
        Skill sql = Skill.builder().name("SQL").build();
        Skill docker = Skill.builder().name("Docker").build();
        List<UserSkill> skills = List.of(
                UserSkill.builder().skill(java).primary(true).build(),
                UserSkill.builder().skill(spring).primary(true).build(),
                UserSkill.builder().skill(sql).primary(true).build(),
                UserSkill.builder().skill(docker).primary(true).build()
        );
        when(userSkillRepository.findByUserIdAndPrimaryTrue(1L)).thenReturn(skills);

        // Step 4: Job Preferences completed
        UserJobPreference jobPref = UserJobPreference.builder()
                .user(sampleUser)
                .jobCategory("Software Development")
                .desiredJobTitles(Set.of("Backend Developer", "Java Developer"))
                .workModes(Set.of("HYBRID", "REMOTE"))
                .preferredLocations(Set.of("Hyderabad", "Bangalore"))
                .employmentTypes(Set.of("FULL_TIME"))
                .build();
        when(jobPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(jobPref));

        // Onboarding progress completed
        UserOnboardingProgress progress = UserOnboardingProgress.builder()
                .user(sampleUser)
                .status(OnboardingStatus.COMPLETED)
                .build();
        when(onboardingProgressRepository.findByUserId(1L)).thenReturn(Optional.of(progress));

        ProfileCompletionResponse response = profileCompletionService.calculateProfileCompletion(1L);

        assertThat(response).isNotNull();
        // Basic (15) + Career (10) + Skills (10) + Job Prefs (10) + 2 (from headline) = 47%
        assertThat(response.getPercentage()).isBetween(45, 55);
        assertThat(response.isFoundationComplete()).isTrue();

        // Check that deeper profile sections are listed in missingSections
        List<String> missingKeys = response.getMissingSections().stream()
                .map(ProfileCompletionResponse.MissingSection::getKey)
                .toList();

        assertThat(missingKeys).contains("EXPERIENCE", "EDUCATION", "PROJECTS", "RESUME", "CERTIFICATIONS");

        // Verify missing sections carry proper redirection tabs and potential points
        ProfileCompletionResponse.MissingSection resumeSection = response.getMissingSections().stream()
                .filter(ms -> "RESUME".equals(ms.getKey()))
                .findFirst()
                .orElse(null);

        assertThat(resumeSection).isNotNull();
        assertThat(resumeSection.getActionUrl()).isEqualTo("#profile");
        assertThat(resumeSection.getTab()).isEqualTo("documents");
        assertThat(resumeSection.getPotentialPoints()).isEqualTo(config.getResume());
    }
}
