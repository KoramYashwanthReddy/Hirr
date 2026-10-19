package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.UserLearningObjectiveDto;
import com.hyrrapp.modules.recommendation.dto.request.UserLearningObjectiveRequest;
import com.hyrrapp.modules.recommendation.dto.response.LearningProgressSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillGapAnalysisResponseDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationConfig;
import com.hyrrapp.modules.recommendation.entity.UserLearningObjective;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.LearningObjectiveStatus;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.SkillGapStatus;
import com.hyrrapp.modules.recommendation.enums.SkillPriority;
import com.hyrrapp.modules.recommendation.repository.UserLearningObjectiveRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.impl.SkillGapRecommendationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserCareerGoal;
import com.hyrrapp.modules.user.entity.UserExperience;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.repository.UserCareerGoalRepository;
import com.hyrrapp.modules.user.repository.UserExperienceRepository;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 15: Skill Gap & Learning Recommendations Tests")
class SkillGapRecommendationServiceTest {

    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RecommendationConfigService configService;
    @Mock
    private UserRecommendationPreferenceRepository preferenceRepository;
    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock
    private UserCareerGoalRepository careerGoalRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserLearningObjectiveRepository learningObjectiveRepository;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @InjectMocks
    private SkillGapRecommendationServiceImpl skillGapService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal adminPrincipal;
    private RecommendationConfig activeConfig;

    @BeforeEach
    void setUp() {
        candidatePrincipal = UserPrincipal.builder()
                .id(10L)
                .email("engineer@hyrrapp.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        activeConfig = RecommendationConfig.builder()
                .engineEnabled(true)
                .skillsEnabled(true)
                .build();
    }

    @Test
    @DisplayName("analyzeSkillGap - Should throw AccessDeniedException when caller is admin")
    void analyzeSkillGap_WhenAdminPrincipal_ThrowsAccessDenied() {
        doThrow(new AccessDeniedException("Administrative accounts are strictly excluded"))
                .when(securityValidator).assertUserNotAdmin(adminPrincipal);

        assertThatThrownBy(() -> skillGapService.analyzeSkillGap(adminPrincipal, "Java Developer"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrative accounts");
    }

    @Test
    @DisplayName("analyzeSkillGap - Should return disabled response when engine or skills disabled")
    void analyzeSkillGap_WhenEngineDisabled_ReturnsDisabledResponse() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.SKILLS), isNull())).thenReturn(false);

        SkillGapAnalysisResponseDto result = skillGapService.analyzeSkillGap(candidatePrincipal, "Java Developer");

        assertThat(result).isNotNull();
        assertThat(result.isInsufficientData()).isTrue();
        assertThat(result.getExplanation()).contains("disabled by administrator configuration");
    }

    @Test
    @DisplayName("analyzeSkillGap - Should return opted-out response when user excluded SKILLS category")
    void analyzeSkillGap_WhenCategoryDisabled_ReturnsDisabledResponse() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.SKILLS), isNull())).thenReturn(true);
        when(preferenceRepository.findByUserId(10L)).thenReturn(Optional.of(
                UserRecommendationPreference.builder()
                        .userId(10L)
                        .excludedCategories("SKILLS,PEOPLE")
                        .build()
        ));

        SkillGapAnalysisResponseDto result = skillGapService.analyzeSkillGap(candidatePrincipal, "Java Developer");

        assertThat(result).isNotNull();
        assertThat(result.isInsufficientData()).isTrue();
        assertThat(result.getExplanation()).contains("opted out of Skill Gap");
    }

    @Test
    @DisplayName("analyzeSkillGap - Should return insufficient data when no active job postings exist")
    void analyzeSkillGap_WhenNoJobsOrData_ReturnsInsufficientData() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.SKILLS), isNull())).thenReturn(true);
        when(preferenceRepository.findByUserId(10L)).thenReturn(Optional.empty());
        when(redisKeyService.getSkillGapAnalysisKey(eq(10L), anyString())).thenReturn("testKey");
        when(cacheService.get(anyString(), any())).thenReturn(Optional.empty());

        when(jobPostingRepository.findActiveJobsWithSkills()).thenReturn(Collections.emptyList());

        SkillGapAnalysisResponseDto result = skillGapService.analyzeSkillGap(candidatePrincipal, "Mobile Engineer");

        assertThat(result).isNotNull();
        assertThat(result.isInsufficientData()).isTrue();
        assertThat(result.getExplanation()).contains("No active job market postings found");
    }

    @Test
    @DisplayName("analyzeSkillGap - Computes coverage, missing skills, and readiness score accurately")
    void analyzeSkillGap_CalculatesSkillsGapAndReadinessScore_Accurately() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.SKILLS), isNull())).thenReturn(true);
        when(preferenceRepository.findByUserId(10L)).thenReturn(Optional.empty());
        when(redisKeyService.getSkillGapAnalysisKey(eq(10L), anyString())).thenReturn("testKey");
        when(cacheService.get(anyString(), any())).thenReturn(Optional.empty());

        // Job postings matching Java Developer
        JobPosting job1 = JobPosting.builder()
                .id(101L)
                .title("Senior Java Developer")
                .department("Engineering")
                .status("ACTIVE")
                .skills("Java, Spring Boot, SQL, Docker")
                .build();
        JobPosting job2 = JobPosting.builder()
                .id(102L)
                .title("Java Backend Engineer")
                .department("Engineering")
                .status("ACTIVE")
                .skills("Java, Spring Boot, Microservices, Kubernetes")
                .build();

        when(jobPostingRepository.findActiveJobsWithSkills()).thenReturn(List.of(job1, job2));

        // User skills: Has Java (verified) and SQL (intermediate), but missing Spring Boot, Docker, Kubernetes
        User testUser = User.builder().id(10L).build();
        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        UserSkill userJava = UserSkill.builder()
                .id(11L)
                .user(testUser)
                .skill(javaSkill)
                .proficiencyLevel("ADVANCED")
                .verifiedStatus("VERIFIED")
                .yearsOfExperience(4.0)
                .build();

        Skill sqlSkill = Skill.builder().id(2L).name("SQL").build();
        UserSkill userSql = UserSkill.builder()
                .id(12L)
                .user(testUser)
                .skill(sqlSkill)
                .proficiencyLevel("INTERMEDIATE")
                .verifiedStatus("DECLARED")
                .yearsOfExperience(2.0)
                .build();

        when(userSkillRepository.findByUserIdWithSkill(10L)).thenReturn(List.of(userJava, userSql));

        // User experience: 3 years
        UserExperience exp = UserExperience.builder()
                .user(testUser)
                .startYear(2023)
                .currentlyWorking(true)
                .build();
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(10L)).thenReturn(List.of(exp));

        SkillGapAnalysisResponseDto result = skillGapService.analyzeSkillGap(candidatePrincipal, "Java Developer");

        assertThat(result).isNotNull();
        assertThat(result.isInsufficientData()).isFalse();
        assertThat(result.getTargetRole()).isEqualTo("Java Developer");
        assertThat(result.getReadinessScore()).isGreaterThan(20.0);
        assertThat(result.getTotalMatchingJobsAnalyzed()).isEqualTo(2);

        // Verify skills breakdown
        List<String> missingOrRelatedSkills = result.getSkills().stream()
                .filter(s -> s.getGapStatus() == SkillGapStatus.MISSING_SKILL || s.getGapStatus() == SkillGapStatus.RELATED_MATCH)
                .map(s -> s.getSkillName().toLowerCase())
                .toList();
        assertThat(missingOrRelatedSkills).contains("spring boot", "kubernetes");

        // Verify strictly missing skill with no related experience
        List<String> strictlyMissing = result.getSkills().stream()
                .filter(s -> s.getGapStatus() == SkillGapStatus.MISSING_SKILL)
                .map(s -> s.getSkillName().toLowerCase())
                .toList();
        assertThat(strictlyMissing).contains("kubernetes");

        // Verify Spring Boot identified as related match due to Java foundation
        List<String> relatedSkills = result.getSkills().stream()
                .filter(s -> s.getGapStatus() == SkillGapStatus.RELATED_MATCH)
                .map(s -> s.getSkillName().toLowerCase())
                .toList();
        assertThat(relatedSkills).contains("spring boot");

        // Verify recommendations generated
        assertThat(result.getRecommendedSkills()).isNotEmpty();
        assertThat(result.getRecommendedSkills().get(0).getSkillName()).isNotEmpty();

        // Verify Redis cache set
        verify(cacheService).set(eq("testKey"), any(), eq(3600L));
    }

    @Test
    @DisplayName("analyzeSkillGap - Recognizes related and partial skills properly")
    void analyzeSkillGap_RecognizesRelatedAndPartialSkills() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.SKILLS), isNull())).thenReturn(true);
        when(preferenceRepository.findByUserId(10L)).thenReturn(Optional.empty());
        when(redisKeyService.getSkillGapAnalysisKey(eq(10L), anyString())).thenReturn("testKey");
        when(cacheService.get(anyString(), any())).thenReturn(Optional.empty());

        JobPosting job = JobPosting.builder()
                .id(201L)
                .title("Cloud Infrastructure Engineer")
                .status("ACTIVE")
                .skills("Kubernetes, Docker")
                .build();
        when(jobPostingRepository.findActiveJobsWithSkills()).thenReturn(List.of(job));

        // User has Docker (which is complementary to Kubernetes)
        Skill dockerSkill = Skill.builder().id(3L).name("Docker").build();
        UserSkill userDocker = UserSkill.builder()
                .id(13L)
                .user(User.builder().id(10L).build())
                .skill(dockerSkill)
                .proficiencyLevel("BEGINNER") // Beginner -> PARTIAL_MATCH
                .verifiedStatus("DECLARED")
                .yearsOfExperience(0.5)
                .build();

        when(userSkillRepository.findByUserIdWithSkill(10L)).thenReturn(List.of(userDocker));
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(10L)).thenReturn(Collections.emptyList());

        SkillGapAnalysisResponseDto result = skillGapService.analyzeSkillGap(candidatePrincipal, "Cloud Infrastructure Engineer");

        assertThat(result).isNotNull();
        assertThat(result.isInsufficientData()).isFalse();

        // Docker should be PARTIAL_MATCH because proficiency is BEGINNER
        Optional<SkillGapStatus> dockerStatus = result.getSkills().stream()
                .filter(s -> s.getSkillName().equalsIgnoreCase("Docker"))
                .map(s -> s.getGapStatus())
                .findFirst();
        assertThat(dockerStatus).contains(SkillGapStatus.PARTIAL_MATCH);

        // Kubernetes should be RELATED_MATCH because user has complementary Docker skill
        Optional<SkillGapStatus> k8sStatus = result.getSkills().stream()
                .filter(s -> s.getSkillName().equalsIgnoreCase("Kubernetes"))
                .map(s -> s.getGapStatus())
                .findFirst();
        assertThat(k8sStatus).contains(SkillGapStatus.RELATED_MATCH);
    }

    @Test
    @DisplayName("getPrioritizedSkillRecommendations - Returns bounded list of ranked skills")
    void getPrioritizedSkillRecommendations_ReturnsRankedRecommendations() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.SKILLS), isNull())).thenReturn(true);
        when(preferenceRepository.findByUserId(10L)).thenReturn(Optional.empty());
        when(redisKeyService.getSkillGapAnalysisKey(eq(10L), anyString())).thenReturn("testKey");
        when(cacheService.get(anyString(), any())).thenReturn(Optional.empty());

        JobPosting job = JobPosting.builder()
                .id(301L)
                .title("Full Stack Engineer")
                .status("ACTIVE")
                .skills("React, Node.js, TypeScript, PostgreSQL, AWS")
                .build();
        when(jobPostingRepository.findActiveJobsWithSkills()).thenReturn(List.of(job));
        when(userSkillRepository.findByUserIdWithSkill(10L)).thenReturn(Collections.emptyList());
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(10L)).thenReturn(Collections.emptyList());

        List<SkillGapRecommendationDto> list = skillGapService.getPrioritizedSkillRecommendations(candidatePrincipal, "Full Stack Engineer", 3);

        assertThat(list).isNotNull();
        assertThat(list).hasSizeLessThanOrEqualTo(3);
        if (!list.isEmpty()) {
            assertThat(list.get(0).getPriority()).isIn(SkillPriority.CRITICAL, SkillPriority.HIGH);
            assertThat(list.get(0).getRecommendedLearningPaths()).isNotEmpty();
        }
    }

    @Test
    @DisplayName("Learning Objectives CRUD - Creates, updates, and deletes with ownership validation")
    void learningObjectives_CreateUpdateDelete_SuccessAndOwnershipEnforced() {
        UserLearningObjectiveRequest createReq = UserLearningObjectiveRequest.builder()
                .skillName("FastAPI")
                .targetRole("Python Backend Engineer")
                .status(LearningObjectiveStatus.PLANNED)
                .priority(SkillPriority.HIGH)
                .notes("Build microservice project")
                .build();

        UserLearningObjective entity = UserLearningObjective.builder()
                .id(101L)
                .userId(10L)
                .skillName("FastAPI")
                .targetRole("Python Backend Engineer")
                .status(LearningObjectiveStatus.PLANNED)
                .priority(SkillPriority.HIGH)
                .notes("Build microservice project")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(learningObjectiveRepository.findByUserIdAndSkillNameIgnoreCaseAndTargetRoleIgnoreCase(10L, "FastAPI", "Python Backend Engineer"))
                .thenReturn(Optional.empty());
        when(skillRepository.findByNameIgnoreCase("FastAPI")).thenReturn(Optional.empty());
        when(learningObjectiveRepository.save(any(UserLearningObjective.class))).thenReturn(entity);

        UserLearningObjectiveDto created = skillGapService.createLearningObjective(candidatePrincipal, createReq);

        assertThat(created).isNotNull();
        assertThat(created.getSkillName()).isEqualTo("FastAPI");
        verify(cacheInvalidationService).invalidateSkillRecommendations(10L);

        // Update objective
        when(learningObjectiveRepository.findById(101L)).thenReturn(Optional.of(entity));
        UserLearningObjectiveRequest updateReq = UserLearningObjectiveRequest.builder()
                .status(LearningObjectiveStatus.COMPLETED)
                .build();

        UserLearningObjectiveDto updated = skillGapService.updateLearningObjective(candidatePrincipal, 101L, updateReq);
        assertThat(updated.getStatus()).isEqualTo(LearningObjectiveStatus.COMPLETED);
        assertThat(entity.getCompletedAt()).isNotNull();

        // Cross-user modification forbidden
        UserPrincipal otherUser = UserPrincipal.builder().id(999L).role(Role.USER).build();
        assertThatThrownBy(() -> skillGapService.updateLearningObjective(otherUser, 101L, updateReq))
                .isInstanceOf(AccessDeniedException.class);

        // Delete objective
        skillGapService.deleteLearningObjective(candidatePrincipal, 101L);
        verify(learningObjectiveRepository).delete(entity);
    }

    @Test
    @DisplayName("getLearningProgressSummary - Calculates rates and objective counts accurately")
    void getLearningProgressSummary_CalculatesProgressAccurately() {
        when(learningObjectiveRepository.countByUserIdAndStatus(10L, LearningObjectiveStatus.PLANNED)).thenReturn(2L);
        when(learningObjectiveRepository.countByUserIdAndStatus(10L, LearningObjectiveStatus.IN_PROGRESS)).thenReturn(1L);
        when(learningObjectiveRepository.countByUserIdAndStatus(10L, LearningObjectiveStatus.COMPLETED)).thenReturn(3L);
        when(learningObjectiveRepository.countByUserIdAndStatus(10L, LearningObjectiveStatus.DISMISSED)).thenReturn(1L);

        LearningProgressSummaryDto summary = skillGapService.getLearningProgressSummary(candidatePrincipal);

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalObjectives()).isEqualTo(7);
        assertThat(summary.getCompletedCount()).isEqualTo(3);
        assertThat(summary.getCompletionRate()).isEqualTo(50.0); // 3 completed out of (7-1) active = 50.0%
    }
}
