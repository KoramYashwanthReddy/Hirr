package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.recommendation.dto.UserSkillDto;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillCreateRequest;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillUpdateRequest;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillMatchResultDto;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.CareerLevel;
import com.hyrrapp.modules.recommendation.enums.ProficiencyLevel;
import com.hyrrapp.modules.recommendation.enums.SkillMatchStatus;
import com.hyrrapp.modules.recommendation.enums.SkillVerificationStatus;
import com.hyrrapp.modules.recommendation.service.RecommendationInterestSignalProvider;
import com.hyrrapp.modules.recommendation.service.impl.CareerIntelligenceServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 09: Career Intelligence Service Tests")
class CareerIntelligenceServiceTest {

    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private UserEducationRepository userEducationRepository;
    @Mock
    private UserCertificationRepository userCertificationRepository;
    @Mock
    private UserCareerGoalRepository userCareerGoalRepository;
    @Mock
    private UserJobPreferenceRepository userJobPreferenceRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider;
    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;
    @Mock
    private RecommendationInterestSignalProvider signalProvider;
    @Mock
    private CacheService cacheService;

    private CareerIntelligenceServiceImpl careerIntelligenceService;

    private User testUser;
    private UserProfile testProfile;
    private Skill skillJava;
    private Skill skillSpring;
    private Skill skillDocker;

    @BeforeEach
    void setUp() {
        lenient().when(interestSignalProvider.getIfAvailable()).thenReturn(signalProvider);
        lenient().when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);

        careerIntelligenceService = new CareerIntelligenceServiceImpl(
                userProfileRepository,
                userExperienceRepository,
                userEducationRepository,
                userCertificationRepository,
                userCareerGoalRepository,
                userJobPreferenceRepository,
                skillRepository,
                userSkillRepository,
                jobPostingRepository,
                userRepository,
                interestSignalProvider,
                cacheServiceProvider
        );

        testUser = User.builder()
                .id(100L)
                .email("test.candidate@hirrapp.com")
                .name("Jane Candidate")
                .role(Role.USER)
                .active(true)
                .build();

        testProfile = UserProfile.builder()
                .id(1L)
                .user(testUser)
                .headline("Senior Java Architect")
                .industry("Information Technology")
                .currentPosition("Lead Engineer")
                .build();

        skillJava = Skill.builder().id(10L).name("Java").category("Backend").build();
        skillSpring = Skill.builder().id(11L).name("Spring Boot").category("Frameworks").build();
        skillDocker = Skill.builder().id(12L).name("Docker").category("DevOps").build();
    }

    @Test
    @DisplayName("getCareerIntelligenceSummary derives structured profile signals correctly")
    void testGetCareerIntelligenceSummary() {
        when(cacheService.get(anyString(), eq(CareerIntelligenceSummaryDto.class))).thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(testProfile));

        // Experiences totaling ~6 years (Senior level)
        UserExperience exp1 = UserExperience.builder()
                .id(1L)
                .title("Lead Engineer")
                .companyName("Tech Corp")
                .startYear(2022)
                .currentlyWorking(true)
                .skills("Java, Spring Boot, Microservices")
                .build();
        UserExperience exp2 = UserExperience.builder()
                .id(2L)
                .title("Software Engineer")
                .companyName("StartUp Inc")
                .startYear(2020)
                .endYear(2022)
                .skills("Java, SQL")
                .build();
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(List.of(exp1, exp2));

        // Skills
        UserSkill us1 = UserSkill.builder()
                .id(101L)
                .user(testUser)
                .skill(skillJava)
                .primary(true)
                .proficiencyLevel("EXPERT")
                .yearsOfExperience(5.0)
                .verifiedStatus("DECLARED")
                .build();
        UserSkill us2 = UserSkill.builder()
                .id(102L)
                .user(testUser)
                .skill(skillSpring)
                .primary(true)
                .proficiencyLevel("ADVANCED")
                .yearsOfExperience(4.0)
                .verifiedStatus("DECLARED")
                .build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1, us2));

        // Education
        UserEducation edu = UserEducation.builder()
                .id(1L)
                .degree("Master of Science")
                .school("Tech University")
                .startYear(2018)
                .endYear(2020)
                .build();
        when(userEducationRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(List.of(edu));

        // Goals
        UserCareerGoal goal = UserCareerGoal.builder().id(1L).goal("Principal Architect").build();
        when(userCareerGoalRepository.findByUserId(100L)).thenReturn(List.of(goal));

        // Job Preferences
        UserJobPreference pref = UserJobPreference.builder()
                .id(1L)
                .desiredJobTitles(Set.of("Principal Architect", "Engineering Director"))
                .workModes(Set.of("REMOTE", "HYBRID"))
                .preferredLocations(Set.of("San Francisco, CA", "Remote"))
                .build();
        when(userJobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.of(pref));

        // Behavioral Intent
        when(signalProvider.getPrimaryIntent(100L)).thenReturn(BehavioralIntent.EXPLORING_OPPORTUNITIES);

        CareerIntelligenceSummaryDto summary = careerIntelligenceService.getCareerIntelligenceSummary(100L);

        assertThat(summary).isNotNull();
        assertThat(summary.getUserId()).isEqualTo(100L);
        assertThat(summary.getHeadline()).isEqualTo("Senior Java Architect");
        assertThat(summary.getCurrentPosition()).isEqualTo("Lead Engineer");
        assertThat(summary.getHighestEducation()).isEqualTo("Master of Science");
        assertThat(summary.getSkillsCount()).isEqualTo(2);
        assertThat(summary.getPrimarySkills()).hasSize(2);
        assertThat(summary.getActiveGoals()).contains("Principal Architect");
        assertThat(summary.getDesiredJobTitles()).contains("Principal Architect");
        assertThat(summary.getPrimaryBehavioralIntent()).isEqualTo(BehavioralIntent.EXPLORING_OPPORTUNITIES);

        // Verification status of Java and Spring Boot should be EVIDENCE_SUPPORTED because they are in exp1/exp2
        assertThat(summary.getAllSkills().get(0).getVerificationStatus()).isEqualTo(SkillVerificationStatus.EVIDENCE_SUPPORTED);

        verify(cacheService).set(startsWith("hirr:rec:career-intel:user:100"), any(), eq(3600L));
    }

    @Test
    @DisplayName("addSkill adds canonical skill with evidence detection and invalidates cache")
    void testAddSkill() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(skillRepository.findByNameIgnoreCase("Docker")).thenReturn(Optional.of(skillDocker));
        when(userSkillRepository.existsByUserIdAndSkillId(100L, 12L)).thenReturn(false);

        UserExperience exp = UserExperience.builder()
                .id(1L)
                .title("DevOps Engineer")
                .description("Configured Docker containers and CI/CD pipelines")
                .build();
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(List.of(exp));

        when(userSkillRepository.save(any(UserSkill.class))).thenAnswer(invocation -> {
            UserSkill us = invocation.getArgument(0);
            us.setId(201L);
            return us;
        });

        UserSkillCreateRequest request = UserSkillCreateRequest.builder()
                .skillName("Docker")
                .proficiencyLevel(ProficiencyLevel.ADVANCED)
                .yearsOfExperience(3.0)
                .isPrimary(true)
                .build();

        UserSkillDto result = careerIntelligenceService.addSkill(100L, request);

        assertThat(result).isNotNull();
        assertThat(result.getSkillName()).isEqualTo("Docker");
        assertThat(result.getProficiencyLevel()).isEqualTo(ProficiencyLevel.ADVANCED);
        assertThat(result.getYearsOfExperience()).isEqualTo(3.0);
        assertThat(result.getVerificationStatus()).isEqualTo(SkillVerificationStatus.EVIDENCE_SUPPORTED);

        verify(userSkillRepository).save(any(UserSkill.class));
        verify(cacheService).delete("hirr:rec:career-intel:user:100");
    }

    @Test
    @DisplayName("addSkill prevents duplicate skills on user profile")
    void testAddSkillDuplicatePrevention() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(skillRepository.findByNameIgnoreCase("Java")).thenReturn(Optional.of(skillJava));
        when(userSkillRepository.existsByUserIdAndSkillId(100L, 10L)).thenReturn(true);

        UserSkillCreateRequest request = UserSkillCreateRequest.builder()
                .skillName("Java")
                .build();

        assertThatThrownBy(() -> careerIntelligenceService.addSkill(100L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already in your profile");

        verify(userSkillRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateSkill modifies proficiency and experience cleanly")
    void testUpdateSkill() {
        UserSkill existing = UserSkill.builder()
                .id(101L)
                .user(testUser)
                .skill(skillJava)
                .proficiencyLevel("INTERMEDIATE")
                .yearsOfExperience(2.0)
                .primary(false)
                .build();

        when(userSkillRepository.findByIdAndUserId(101L, 100L)).thenReturn(Optional.of(existing));
        when(userSkillRepository.save(any(UserSkill.class))).thenAnswer(i -> i.getArgument(0));

        UserSkillUpdateRequest updateRequest = UserSkillUpdateRequest.builder()
                .proficiencyLevel(ProficiencyLevel.EXPERT)
                .yearsOfExperience(6.0)
                .isPrimary(true)
                .build();

        UserSkillDto updated = careerIntelligenceService.updateSkill(100L, 101L, updateRequest);

        assertThat(updated).isNotNull();
        assertThat(updated.getProficiencyLevel()).isEqualTo(ProficiencyLevel.EXPERT);
        assertThat(updated.getYearsOfExperience()).isEqualTo(6.0);
        assertThat(updated.isPrimary()).isTrue();

        verify(cacheService).delete("hirr:rec:career-intel:user:100");
    }

    @Test
    @DisplayName("removeSkill deletes skill association and evicts cache")
    void testRemoveSkill() {
        UserSkill existing = UserSkill.builder().id(101L).user(testUser).skill(skillJava).build();
        when(userSkillRepository.findByIdAndUserId(101L, 100L)).thenReturn(Optional.of(existing));

        careerIntelligenceService.removeSkill(100L, 101L);

        verify(userSkillRepository).delete(existing);
        verify(cacheService).delete("hirr:rec:career-intel:user:100");
    }

    @Test
    @DisplayName("matchSkillsToJob computes deterministic match percentage and status")
    void testMatchSkillsToJob() {
        JobPosting job = JobPosting.builder()
                .id(50L)
                .title("Senior Backend Engineer")
                .company("Acme Corp")
                .skills("Java, Spring Boot, Docker, Kubernetes")
                .experienceLevel("Senior Level")
                .build();

        when(jobPostingRepository.findById(50L)).thenReturn(Optional.of(job));

        UserSkill us1 = UserSkill.builder().id(1L).user(testUser).skill(skillJava).proficiencyLevel("EXPERT").build();
        UserSkill us2 = UserSkill.builder().id(2L).user(testUser).skill(skillSpring).proficiencyLevel("ADVANCED").build();
        UserSkill us3 = UserSkill.builder().id(3L).user(testUser).skill(skillDocker).proficiencyLevel("INTERMEDIATE").build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1, us2, us3));
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(Collections.emptyList());

        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(testProfile));

        // User has Java, Spring Boot, Docker. Missing Kubernetes. Matched: 3 of 4 -> 75.0% -> HIGH_MATCH
        SkillMatchResultDto result = careerIntelligenceService.matchSkillsToJob(100L, 50L);

        assertThat(result).isNotNull();
        assertThat(result.getJobId()).isEqualTo(50L);
        assertThat(result.getTotalJobSkills()).isEqualTo(4);
        assertThat(result.getMatchedSkillsCount()).isEqualTo(3);
        assertThat(result.getMissingSkillsCount()).isEqualTo(1);
        assertThat(result.getMissingSkills()).contains("Kubernetes");
        assertThat(result.getSkillCoveragePercentage()).isEqualTo(75.0);
        assertThat(result.getMatchStatus()).isEqualTo(SkillMatchStatus.HIGH_MATCH);
        assertThat(result.getExplanation()).contains("75.0% coverage");
    }

    @Test
    @DisplayName("matchSkillsToJob handles jobs with no structured skills gracefully")
    void testMatchSkillsNoJobSkills() {
        JobPosting job = JobPosting.builder()
                .id(55L)
                .title("General Specialist")
                .company("Generic Corp")
                .skills(null)
                .build();

        when(jobPostingRepository.findById(55L)).thenReturn(Optional.of(job));
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(Collections.emptyList());
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(Collections.emptyList());

        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(testProfile));

        SkillMatchResultDto result = careerIntelligenceService.matchSkillsToJob(100L, 55L);

        assertThat(result).isNotNull();
        assertThat(result.getTotalJobSkills()).isEqualTo(0);
        assertThat(result.getMatchStatus()).isEqualTo(SkillMatchStatus.INSUFFICIENT_DATA);
        assertThat(result.getExplanation()).contains("no structured skill requirements");
    }
}
