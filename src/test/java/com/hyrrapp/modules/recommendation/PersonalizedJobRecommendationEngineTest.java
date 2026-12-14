package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.JobRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.CareerLevel;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import com.hyrrapp.modules.recommendation.service.RecommendationInterestSignalProvider;
import com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService;
import com.hyrrapp.modules.recommendation.service.impl.JobRecommendationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserJobPreferencesJsonStore;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 11: Personalized Job Recommendation Engine Tests")
class PersonalizedJobRecommendationEngineTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private RecommendationPreferenceService preferenceService;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private UserJobPreferencesJsonStore jobPreferenceRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserSavedJobRepository savedJobRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private RecommendationFeedbackService feedbackService;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider;

    @Mock
    private CareerIntelligenceService careerIntelligenceService;

    @Mock
    private ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider;

    @Mock
    private RecommendationInterestSignalProvider interestProvider;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationConfigProperties configProperties;
    private RecommendationMapper recommendationMapper;
    private ObjectMapper objectMapper;
    private JobRecommendationServiceImpl jobRecommendationService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal adminPrincipal;
    private Pageable pageable;

    @BeforeEach
    void setUp() {
        recommendationMapper = new RecommendationMapper();
        objectMapper = new ObjectMapper();
        configProperties = new RecommendationConfigProperties();

        jobRecommendationService = new JobRecommendationServiceImpl(
                jobPostingRepository,
                preferenceService,
                feedbackRepository,
                jobPreferenceRepository,
                userSkillRepository,
                savedJobRepository,
                securityValidator,
                recommendationMapper,
                feedbackService,
                jobApplicationRepository,
                careerIntelligenceServiceProvider,
                interestSignalProvider,
                cacheServiceProvider,
                redisKeyService,
                cacheInvalidationService,
                configProperties,
                objectMapper
        );

        candidatePrincipal = UserPrincipal.builder()
                .id(42L)
                .email("candidate@hyrrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        pageable = PageRequest.of(0, 10);
    }

    @Test
    @DisplayName("Should exclude inactive, expired deadline, or dismissed jobs from recommendations")
    void shouldFilterIneligibleJobs() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(50)
                .build();
        when(preferenceService.getPreferences(42L)).thenReturn(prefs);

        JobPosting activeJob = JobPosting.builder()
                .id(101L)
                .title("Senior Java Engineer")
                .company("Acme Corp")
                .status("ACTIVE")
                .build();

        JobPosting inactiveJob = JobPosting.builder()
                .id(102L)
                .title("DevOps Engineer")
                .company("Beta LLC")
                .status("CLOSED")
                .build();

        JobPosting expiredJob = JobPosting.builder()
                .id(103L)
                .title("Frontend Developer")
                .company("Gamma Inc")
                .status("ACTIVE")
                .applicationDeadline("2020-01-01")
                .build();

        JobPosting dismissedJob = JobPosting.builder()
                .id(104L)
                .title("Data Scientist")
                .company("Delta AI")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findAll()).thenReturn(List.of(activeJob, inactiveJob, expiredJob, dismissedJob));
        when(feedbackService.getSuppressedTargetIds(42L, RecommendationCategory.JOBS)).thenReturn(Set.of(104L));
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(Collections.emptyList());

        PageResponse<JobRecommendationDto> result = jobRecommendationService.getRecommendedJobs(candidatePrincipal, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getJobId()).isEqualTo(101L);
        verify(securityValidator).assertUserNotAdmin(candidatePrincipal);
    }

    @Test
    @DisplayName("Should exclude already applied jobs when excludeApplied is true")
    void shouldExcludeAlreadyAppliedJobs() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(50)
                .build();
        when(preferenceService.getPreferences(42L)).thenReturn(prefs);

        JobPosting job1 = JobPosting.builder()
                .id(201L)
                .title("Full Stack Engineer")
                .company("Stripe")
                .status("ACTIVE")
                .build();

        JobPosting job2 = JobPosting.builder()
                .id(202L)
                .title("Cloud Architect")
                .company("AWS")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findAll()).thenReturn(List.of(job1, job2));
        when(feedbackService.getSuppressedTargetIds(42L, RecommendationCategory.JOBS)).thenReturn(Collections.emptySet());

        JobApplication app = JobApplication.builder()
                .id(501L)
                .companyName("Stripe")
                .jobTitle("Full Stack Engineer")
                .build();
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(List.of(app));

        JobRecommendationRequest request = JobRecommendationRequest.builder()
                .excludeApplied(true)
                .build();

        PageResponse<JobRecommendationDto> result = jobRecommendationService.getRecommendedJobs(
                candidatePrincipal, request, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getJobId()).isEqualTo(202L);
    }

    @Test
    @DisplayName("Should include already applied jobs with hasApplied=true when excludeApplied is false")
    void shouldIncludeAppliedJobsWhenRequested() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(50)
                .build();
        when(preferenceService.getPreferences(42L)).thenReturn(prefs);

        JobPosting job1 = JobPosting.builder()
                .id(301L)
                .title("SRE Specialist")
                .company("Netflix")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findAll()).thenReturn(List.of(job1));
        when(feedbackService.getSuppressedTargetIds(42L, RecommendationCategory.JOBS)).thenReturn(Collections.emptySet());

        JobApplication app = JobApplication.builder()
                .id(502L)
                .companyName("Netflix")
                .jobTitle("SRE Specialist")
                .build();
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(List.of(app));

        JobRecommendationRequest request = JobRecommendationRequest.builder()
                .excludeApplied(false)
                .build();

        PageResponse<JobRecommendationDto> result = jobRecommendationService.getRecommendedJobs(
                candidatePrincipal, request, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getJobId()).isEqualTo(301L);
        assertThat(result.getContent().get(0).getHasApplied()).isTrue();
    }

    @Test
    @DisplayName("Should evaluate skill relevance and boost match score")
    void shouldBoostScoreForMatchedSkills() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(50)
                .build();
        when(preferenceService.getPreferences(42L)).thenReturn(prefs);

        JobPosting job = JobPosting.builder()
                .id(401L)
                .title("Java Specialist")
                .company("Oracle")
                .skills("Java, Spring Boot, Docker, Kubernetes")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findAll()).thenReturn(List.of(job));
        when(feedbackService.getSuppressedTargetIds(42L, RecommendationCategory.JOBS)).thenReturn(Collections.emptySet());
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(Collections.emptyList());

        Skill skill1 = Skill.builder().id(1L).name("Java").build();
        Skill skill2 = Skill.builder().id(2L).name("Spring Boot").build();
        UserSkill us1 = UserSkill.builder().id(11L).skill(skill1).build();
        UserSkill us2 = UserSkill.builder().id(12L).skill(skill2).build();

        when(userSkillRepository.findByUserIdWithSkill(42L)).thenReturn(List.of(us1, us2));

        PageResponse<JobRecommendationDto> result = jobRecommendationService.getRecommendedJobs(candidatePrincipal, pageable);

        assertThat(result.getContent()).hasSize(1);
        JobRecommendationDto item = result.getContent().get(0);
        // Base 65 + (2 skills * 5 = 10) = 75
        assertThat(item.getMatchScore()).isGreaterThanOrEqualTo(75);
        assertThat(item.getMatchedSkills()).containsExactlyInAnyOrder("Java", "Spring Boot");
        assertThat(item.getMatchHighlights()).anyMatch(h -> h.contains("matching skill"));
    }

    @Test
    @DisplayName("Should align with UserJobPreference and CareerIntelligence summary")
    void shouldScoreCareerIntelligenceAndPreferences() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(50)
                .build();
        when(preferenceService.getPreferences(42L)).thenReturn(prefs);

        JobPosting job = JobPosting.builder()
                .id(501L)
                .title("Principal Software Architect")
                .company("Microsoft")
                .location("Bangalore, Remote")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD_PRINCIPAL")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now().minusHours(12))
                .build();

        when(jobPostingRepository.findAll()).thenReturn(List.of(job));
        when(feedbackService.getSuppressedTargetIds(42L, RecommendationCategory.JOBS)).thenReturn(Collections.emptySet());
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(Collections.emptyList());

        UserJobPreference ujp = UserJobPreference.builder()
                .desiredJobTitles(Set.of("Principal Software Architect"))
                .preferredLocations(Set.of("Bangalore"))
                .employmentTypes(Set.of("FULL_TIME"))
                .workModes(Set.of("REMOTE"))
                .build();
        when(jobPreferenceRepository.findByUserId(42L)).thenReturn(Optional.of(ujp));

        when(careerIntelligenceServiceProvider.getIfAvailable()).thenReturn(careerIntelligenceService);
        CareerIntelligenceSummaryDto careerDto = CareerIntelligenceSummaryDto.builder()
                .careerLevel(CareerLevel.LEAD_PRINCIPAL)
                .desiredJobTitles(Set.of("Principal Software Architect"))
                .build();
        when(careerIntelligenceService.getCareerIntelligenceSummary(42L)).thenReturn(careerDto);

        when(interestSignalProvider.getIfAvailable()).thenReturn(interestProvider);
        when(interestProvider.getPrimaryIntent(42L)).thenReturn(BehavioralIntent.ACTIVELY_JOB_SEEKING);

        when(savedJobRepository.findJobIdsByUserId(42L)).thenReturn(List.of(501L));

        PageResponse<JobRecommendationDto> result = jobRecommendationService.getRecommendedJobs(candidatePrincipal, pageable);

        assertThat(result.getContent()).hasSize(1);
        JobRecommendationDto item = result.getContent().get(0);
        assertThat(item.getMatchScore()).isGreaterThanOrEqualTo(90);
        assertThat(item.getIsSaved()).isTrue();
        assertThat(item.getMatchHighlights()).contains("Matches target title", "Preferred Location", "Matches FULL_TIME");
    }

    @Test
    @DisplayName("Should filter jobs by search query, location, employment type and salary")
    void shouldApplyDetailedFilterCriteria() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(50)
                .build();
        when(preferenceService.getPreferences(42L)).thenReturn(prefs);

        JobPosting job1 = JobPosting.builder()
                .id(601L)
                .title("Go Engineer")
                .company("Docker")
                .location("San Francisco, CA")
                .employmentType("CONTRACT")
                .salaryRange("$140,000 - $180,000")
                .status("ACTIVE")
                .build();

        JobPosting job2 = JobPosting.builder()
                .id(602L)
                .title("Python Specialist")
                .company("OpenAI")
                .location("New York, NY")
                .employmentType("FULL_TIME")
                .salaryRange("$200,000 - $250,000")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findAll()).thenReturn(List.of(job1, job2));
        when(feedbackService.getSuppressedTargetIds(42L, RecommendationCategory.JOBS)).thenReturn(Collections.emptySet());
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(Collections.emptyList());

        JobRecommendationRequest request = JobRecommendationRequest.builder()
                .query("Python")
                .location("New York")
                .employmentType("FULL_TIME")
                .minSalary(new BigDecimal("190000"))
                .build();

        PageResponse<JobRecommendationDto> result = jobRecommendationService.getRecommendedJobs(
                candidatePrincipal, request, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getJobId()).isEqualTo(602L);
        assertThat(result.getContent().get(0).getCompanyName()).isEqualTo("OpenAI");
    }

    @Test
    @DisplayName("Should serve from Redis cache when cache key exists")
    void shouldReturnCachedFeedWhenAvailable() throws Exception {
        when(preferenceService.getPreferences(42L)).thenReturn(
                RecommendationPreferencesDto.builder().build());

        when(redisKeyService.getJobRecommendationFeedKey(eq(42L), eq(0), eq(10), anyString()))
                .thenReturn("hirr:rec:jobs:42:p0:s10:hash");

        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);

        JobRecommendationDto cachedJob = JobRecommendationDto.builder()
                .jobId(777L)
                .title("Cached Lead")
                .matchScore(95)
                .build();

        PageResponse<JobRecommendationDto> expected = PageResponse.of(
                new org.springframework.data.domain.PageImpl<>(List.of(cachedJob), pageable, 1));

        String cachedJson = objectMapper.writeValueAsString(expected);
        when(cacheService.getString("hirr:rec:jobs:42:p0:s10:hash")).thenReturn(Optional.of(cachedJson));

        PageResponse<JobRecommendationDto> result = jobRecommendationService.getRecommendedJobs(candidatePrincipal, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getJobId()).isEqualTo(777L);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("Cached Lead");

        // Database should never be queried on cache hit
        verify(jobPostingRepository, never()).findAll();
    }

    @Test
    @DisplayName("Should strictly forbid administrative accounts from accessing candidate job recommendations")
    void shouldForbidAdminAccounts() {
        doThrow(new AccessDeniedException("Administrative accounts are excluded"))
                .when(securityValidator).assertUserNotAdmin(adminPrincipal);

        assertThrows(AccessDeniedException.class, () ->
                jobRecommendationService.getRecommendedJobs(adminPrincipal, pageable));
    }
}
