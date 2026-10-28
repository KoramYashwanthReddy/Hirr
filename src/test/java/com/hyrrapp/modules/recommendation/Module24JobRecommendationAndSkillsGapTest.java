package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.dto.response.JobSkillsGapResponseDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.impl.CandidateJobMatchingServiceImpl;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive automated tests for Module 24: Rule-Based Job Recommendations,
 * Matching & Skills Gap Analysis.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 24 - Rule-Based Job Recommendations, Matching & Skills Gap Analysis Tests")
class Module24JobRecommendationAndSkillsGapTest {

    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RecommendationConfigService configService;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private UserEducationRepository userEducationRepository;
    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock
    private UserCareerGoalRepository careerGoalRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private CandidateJobMatchRepository matchRepository;
    @Mock
    private UserRecommendationPreferenceRepository preferenceRepository;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;
    @Mock
    private JobTaxonomyService taxonomyService;

    private CandidateJobMatchingServiceImpl matchingService;
    private UserPrincipal candidatePrincipal;
    private JobPosting activeJob;

    @BeforeEach
    void setUp() {
        matchingService = new CandidateJobMatchingServiceImpl(
                securityValidator,
                configService,
                jobPostingRepository,
                userRepository,
                userProfileRepository,
                userSkillRepository,
                userExperienceRepository,
                userEducationRepository,
                jobPreferenceRepository,
                careerGoalRepository,
                jobApplicationRepository,
                matchRepository,
                preferenceRepository,
                cacheService,
                redisKeyService,
                cacheInvalidationService
        );

        ObjectProvider<JobTaxonomyService> taxonomyProvider = mock(ObjectProvider.class);
        when(taxonomyProvider.getIfAvailable()).thenReturn(taxonomyService);
        matchingService.setTaxonomyServiceProvider(taxonomyProvider);

        candidatePrincipal = UserPrincipal.builder()
                .id(100L)
                .email("candidate@hyrrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        activeJob = JobPosting.builder()
                .id(501L)
                .title("Senior Java Software Engineer")
                .company("CloudScale Inc")
                .companyDomain("cloudscale.io")
                .companyId(10L)
                .location("Hyderabad, India (Hybrid)")
                .department("Engineering")
                .employmentType("FULL_TIME")
                .experienceLevel("Senior")
                .salaryRange("₹25L - ₹35L")
                .status("ACTIVE")
                .skills("Java, Spring Boot, PostgreSQL, Docker, Kubernetes")
                .requiredSkills("Java, Spring Boot, PostgreSQL")
                .preferredSkills("Docker, Kubernetes, AWS")
                .createdAt(LocalDateTime.now().minusDays(2))
                .build();

        when(configService.isEngineEnabled(any())).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.JOBS), any())).thenReturn(true);
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.empty());
        when(redisKeyService.getCandidateJobCompatibilityKey(anyLong(), anyLong())).thenReturn("test-compat-key");
        when(cacheService.get(anyString(), any())).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Skills Gap: Accurate separation of required and preferred skills with coverage")
    void testSkillsGapRequiredAndPreferredSeparation() {
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));

        Skill javaSkill = new Skill();
        javaSkill.setId(1L);
        javaSkill.setName("Java");

        Skill springSkill = new Skill();
        springSkill.setId(2L);
        springSkill.setName("Spring Boot");

        Skill awsSkill = new Skill();
        awsSkill.setId(3L);
        awsSkill.setName("AWS");

        User user = User.builder().id(100L).email("candidate@hyrrapp.com").role(Role.USER).active(true).build();
        UserSkill us1 = UserSkill.builder().user(user).skill(javaSkill).proficiencyLevel("ADVANCED").verifiedStatus("VERIFIED").build();
        UserSkill us2 = UserSkill.builder().user(user).skill(springSkill).proficiencyLevel("INTERMEDIATE").verifiedStatus("UNVERIFIED").build();
        UserSkill us3 = UserSkill.builder().user(user).skill(awsSkill).proficiencyLevel("INTERMEDIATE").verifiedStatus("UNVERIFIED").build();

        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1, us2, us3));

        JobSkillsGapResponseDto gap = matchingService.getJobSkillsGap(candidatePrincipal, 501L);

        assertThat(gap).isNotNull();
        assertThat(gap.getJobId()).isEqualTo(501L);
        assertThat(gap.getAnalysisStatus()).isEqualTo("COMPLETE");
        assertThat(gap.isComplete()).isTrue();
        assertThat(gap.isProfileIncomplete()).isFalse();

        // Required: Java, Spring Boot, PostgreSQL
        assertThat(gap.getMatchingRequiredSkills()).containsExactlyInAnyOrder("Java", "Spring Boot");
        assertThat(gap.getMissingRequiredSkills()).containsExactly("PostgreSQL");
        assertThat(gap.getRequiredSkillCoverage()).isEqualTo(66.7);

        // Preferred: Docker, Kubernetes, AWS
        assertThat(gap.getMatchingPreferredSkills()).containsExactly("AWS");
        assertThat(gap.getMissingPreferredSkills()).containsExactlyInAnyOrder("Docker", "Kubernetes");
        assertThat(gap.getPreferredSkillCoverage()).isEqualTo(33.3);

        // Honest missing skill phrasing
        assertThat(gap.getSummaryMessage()).contains("1 skill(s) are not listed in your profile");
        assertThat(gap.getAdviceMessage()).contains("Note: Skills marked unlisted are simply not present in your HirrApp profile");
    }

    @Test
    @DisplayName("Skills Gap: Normalizes skill aliases deterministically using JobTaxonomyService")
    void testSkillAliasNormalization() {
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));
        when(taxonomyService.resolveSkillAlias("postgres")).thenReturn("postgresql");
        when(taxonomyService.resolveSkillAlias("k8s")).thenReturn("kubernetes");

        Skill pgSkill = new Skill();
        pgSkill.setId(11L);
        pgSkill.setName("postgres");

        Skill k8sSkill = new Skill();
        k8sSkill.setId(12L);
        k8sSkill.setName("k8s");

        User user = User.builder().id(100L).email("candidate@hyrrapp.com").role(Role.USER).active(true).build();
        UserSkill us1 = UserSkill.builder().user(user).skill(pgSkill).proficiencyLevel("ADVANCED").build();
        UserSkill us2 = UserSkill.builder().user(user).skill(k8sSkill).proficiencyLevel("INTERMEDIATE").build();

        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1, us2));

        JobSkillsGapResponseDto gap = matchingService.getJobSkillsGap(candidatePrincipal, 501L);

        // PostgreSQL should match via alias postgres
        assertThat(gap.getMatchingRequiredSkills()).contains("PostgreSQL");
        // Kubernetes should match via alias k8s
        assertThat(gap.getMatchingPreferredSkills()).contains("Kubernetes");
    }

    @Test
    @DisplayName("Skills Gap: Handles incomplete candidate profile honestly without fabricated deficiencies")
    void testIncompleteCandidateProfileSkillsGap() {
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(Collections.emptyList());

        JobSkillsGapResponseDto gap = matchingService.getJobSkillsGap(candidatePrincipal, 501L);

        assertThat(gap.getAnalysisStatus()).isEqualTo("INSUFFICIENT_PROFILE_DATA");
        assertThat(gap.isProfileIncomplete()).isTrue();
        assertThat(gap.getMatchingRequiredSkills()).isEmpty();
        assertThat(gap.getMissingRequiredSkills()).containsExactlyInAnyOrder("Java", "Spring Boot", "PostgreSQL");
        assertThat(gap.getSummaryMessage()).contains("Your profile does not currently list any skills");
        assertThat(gap.getAdviceMessage()).contains("Update your profile with your verified skills");
    }

    @Test
    @DisplayName("Skills Gap: Handles job with no structured skills safely without zero division")
    void testNoStructuredSkillsJob() {
        JobPosting jobNoSkills = JobPosting.builder()
                .id(502L)
                .title("General Consultant")
                .company("Advisory Partners")
                .status("ACTIVE")
                .skills("")
                .requiredSkills("")
                .preferredSkills("")
                .build();
        when(jobPostingRepository.findById(502L)).thenReturn(Optional.of(jobNoSkills));

        Skill s = new Skill();
        s.setName("Java");
        User user = User.builder().id(100L).role(Role.USER).build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(
                UserSkill.builder().user(user).skill(s).build()
        ));

        JobSkillsGapResponseDto gap = matchingService.getJobSkillsGap(candidatePrincipal, 502L);

        assertThat(gap.getAnalysisStatus()).isEqualTo("NO_STRUCTURED_SKILLS");
        assertThat(gap.getRequiredSkillCoverage()).isNull();
        assertThat(gap.getPreferredSkillCoverage()).isNull();
        assertThat(gap.getSummaryMessage()).contains("has not specified structured required or preferred skills");
    }

    @Test
    @DisplayName("Eligibility: Excludes expired jobs from matching and skills gap analysis")
    void testExpiredJobExclusion() {
        activeJob.setExpiresAt(LocalDateTime.now().minusDays(1));
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));

        assertThatThrownBy(() -> matchingService.getJobSkillsGap(candidatePrincipal, 501L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("expired");

        JobCompatibilityResponseDto compat = matchingService.evaluateJobCompatibility(candidatePrincipal, 501L);
        assertThat(compat.isInsufficientData()).isTrue();
        assertThat(compat.getOverallExplanation()).contains("expired");
    }

    @Test
    @DisplayName("Eligibility: Excludes future-scheduled jobs from matching and skills gap analysis")
    void testFutureScheduledJobExclusion() {
        activeJob.setScheduledPublishAt(LocalDateTime.now().plusDays(3));
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));

        assertThatThrownBy(() -> matchingService.getJobSkillsGap(candidatePrincipal, 501L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not yet published");

        JobCompatibilityResponseDto compat = matchingService.evaluateJobCompatibility(candidatePrincipal, 501L);
        assertThat(compat.isInsufficientData()).isTrue();
        assertThat(compat.getOverallExplanation()).contains("not yet published");
    }

    @Test
    @DisplayName("Compatibility Scoring: Generates deterministic explainable reason codes")
    void testCompatibilityReasonCodesAndExplanation() {
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));

        Skill s1 = new Skill();
        s1.setName("Java");
        User user = User.builder().id(100L).role(Role.USER).build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(
                UserSkill.builder().user(user).skill(s1).proficiencyLevel("ADVANCED").verifiedStatus("VERIFIED").build()
        ));

        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(List.of(
                UserExperience.builder().user(user).startYear(2018).endYear(2024).title("Software Engineer").build()
        ));

        when(jobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.of(
                UserJobPreference.builder()
                        .user(user)
                        .desiredJobTitles(Set.of("Java Engineer"))
                        .employmentTypes(Set.of("FULL_TIME"))
                        .jobCategory("Engineering")
                        .preferredLocations(Set.of("Hyderabad"))
                        .build()
        ));

        JobCompatibilityResponseDto response = matchingService.evaluateJobCompatibility(candidatePrincipal, 501L);

        assertThat(response).isNotNull();
        assertThat(response.getCompatibilityScore()).isBetween(50.0, 100.0);
        assertThat(response.getReasonCodes()).contains("SKILL_OVERLAP", "CATEGORY_MATCH", "EXPERIENCE_COMPATIBLE", "LOCATION_PREFERENCE_MATCH", "EMPLOYMENT_TYPE_MATCH");
        assertThat(response.getReasonDescriptions()).isNotEmpty();
        assertThat(response.getScoreInterpretation()).contains("rule-based heuristic");
        assertThat(response.getScoreInterpretation()).contains("not an automated hiring decision");
        assertThat(response.isProfileIncomplete()).isFalse();
    }

    @Test
    @DisplayName("Determinism: Identical inputs produce identical compatibility scores")
    void testCompatibilityDeterminism() {
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));

        JobCompatibilityResponseDto res1 = matchingService.evaluateJobCompatibility(candidatePrincipal, 501L);
        JobCompatibilityResponseDto res2 = matchingService.evaluateJobCompatibility(candidatePrincipal, 501L);

        assertThat(res1.getCompatibilityScore()).isEqualTo(res2.getCompatibilityScore());
        assertThat(res1.getCompatibilityLevel()).isEqualTo(res2.getCompatibilityLevel());
        assertThat(res1.getMatchedRequiredSkills()).isEqualTo(res2.getMatchedRequiredSkills());
        assertThat(res1.getReasonCodes()).isEqualTo(res2.getReasonCodes());
    }

    @Test
    @DisplayName("Security: Admin role cannot access candidate recommendations")
    void testSecurityEnforcementAdminForbidden() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
        doThrow(new AccessDeniedException("Admins cannot access candidate recommendations"))
                .when(securityValidator).assertUserNotAdmin(adminPrincipal);

        assertThatThrownBy(() -> matchingService.evaluateJobCompatibility(adminPrincipal, 501L))
                .isInstanceOf(AccessDeniedException.class);
    }
}
