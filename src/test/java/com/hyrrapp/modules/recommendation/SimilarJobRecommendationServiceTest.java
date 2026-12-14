package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.SimilarJobDto;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.enums.CareerLevel;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import com.hyrrapp.modules.recommendation.service.impl.SimilarJobRecommendationServiceImpl;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 12: Similar Jobs & Alternative Opportunities Tests")
class SimilarJobRecommendationServiceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserJobPreferencesJsonStore jobPreferenceRepository;

    @Mock
    private UserSavedJobRepository savedJobRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private RecommendationFeedbackService feedbackService;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider;

    @Mock
    private CareerIntelligenceService careerIntelligenceService;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationMapper recommendationMapper;
    private RecommendationConfigProperties configProperties;
    private ObjectMapper objectMapper;

    private SimilarJobRecommendationServiceImpl service;

    private UserPrincipal testUser;
    private UserPrincipal adminUser;
    private JobPosting referenceJob;
    private JobPosting similarJob1;
    private JobPosting similarJob2;
    private JobPosting closedJob;

    @BeforeEach
    void setUp() {
        recommendationMapper = new RecommendationMapper();
        configProperties = new RecommendationConfigProperties();
        objectMapper = new ObjectMapper();

        testUser = UserPrincipal.builder()
                .id(100L)
                .email("candidate@hyrrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminUser = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        referenceJob = JobPosting.builder()
                .id(1L)
                .title("Java Backend Developer")
                .company("Acme Corp")
                .companyDomain("Fintech")
                .location("Hyderabad, India (Hybrid)")
                .employmentType("FULL_TIME")
                .department("Engineering")
                .experienceLevel("MID")
                .salaryRange("$100,000 - $130,000")
                .skills("Java, Spring Boot, PostgreSQL, Microservices")
                .status("ACTIVE")
                .applicationsCount(5)
                .createdAt(LocalDateTime.now().minusDays(5))
                .build();

        similarJob1 = JobPosting.builder()
                .id(2L)
                .title("Spring Boot Engineer")
                .company("GlobalTech")
                .companyDomain("Fintech")
                .location("Hyderabad, India (Hybrid)")
                .employmentType("FULL_TIME")
                .department("Engineering")
                .experienceLevel("MID")
                .salaryRange("$110,000 - $140,000")
                .skills("Java, Spring Boot, Redis, PostgreSQL")
                .status("ACTIVE")
                .applicationsCount(3)
                .createdAt(LocalDateTime.now().minusDays(2))
                .build();

        similarJob2 = JobPosting.builder()
                .id(3L)
                .title("Senior Cloud Backend Architect")
                .company("CloudWorks")
                .companyDomain("Cloud")
                .location("Remote")
                .employmentType("FULL_TIME")
                .department("Engineering")
                .experienceLevel("SENIOR")
                .salaryRange("$160,000 - $190,000")
                .skills("Java, AWS, Kubernetes, Microservices")
                .status("ACTIVE")
                .applicationsCount(8)
                .createdAt(LocalDateTime.now().minusDays(3))
                .build();

        closedJob = JobPosting.builder()
                .id(4L)
                .title("Java Developer")
                .company("OldTech")
                .skills("Java, Spring Boot")
                .status("CLOSED")
                .build();

        service = new SimilarJobRecommendationServiceImpl(
                jobPostingRepository,
                userSkillRepository,
                jobPreferenceRepository,
                savedJobRepository,
                jobApplicationRepository,
                feedbackService,
                securityValidator,
                recommendationMapper,
                careerIntelligenceServiceProvider,
                cacheServiceProvider,
                redisKeyService,
                cacheInvalidationService,
                configProperties,
                objectMapper
        );
    }

    // ---------------------------------------------------------------------------------------------
    // MODE A: SIMILAR JOBS TESTS
    // ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("Mode A: Similar Jobs - Should return relevant opportunities excluding reference and closed jobs")
    void getSimilarJobs_ShouldReturnSimilarOpportunities() {
        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(referenceJob));
        when(jobPostingRepository.findAll()).thenReturn(List.of(referenceJob, similarJob1, similarJob2, closedJob));

        PageResponse<SimilarJobDto> response = service.getSimilarJobs(1L, null, PageRequest.of(0, 10));

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isNotEmpty();

        // Must exclude reference job itself
        assertThat(response.getContent()).noneMatch(j -> j.getJobId().equals(1L));

        // Must exclude closed job
        assertThat(response.getContent()).noneMatch(j -> j.getJobId().equals(4L));

        // Top match should be similarJob1 (Spring Boot Engineer with high skill and location overlap)
        SimilarJobDto topMatch = response.getContent().get(0);
        assertThat(topMatch.getJobId()).isEqualTo(2L);
        assertThat(topMatch.getTitle()).isEqualTo("Spring Boot Engineer");
        assertThat(topMatch.getSimilarityScore()).isGreaterThanOrEqualTo(75);
        assertThat(topMatch.getCommonSkills()).contains("Java", "Spring Boot", "PostgreSQL");
        assertThat(topMatch.getSimilarityReason()).contains("Shares required skills");
    }

    @Test
    @DisplayName("Mode A: Similar Jobs - Should exclude user-dismissed jobs when authenticated")
    void getSimilarJobs_ShouldExcludeUserDismissals() {
        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(referenceJob));
        when(jobPostingRepository.findAll()).thenReturn(List.of(referenceJob, similarJob1, similarJob2));
        when(feedbackService.getSuppressedTargetIds(100L, RecommendationCategory.JOBS)).thenReturn(Set.of(2L));
        when(feedbackService.getSuppressedTargetIds(100L, RecommendationCategory.SIMILAR_JOBS)).thenReturn(Collections.emptySet());

        PageResponse<SimilarJobDto> response = service.getSimilarJobs(1L, testUser, PageRequest.of(0, 10));

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getJobId()).isEqualTo(3L);
        verify(securityValidator).assertUserNotAdmin(testUser);
    }

    @Test
    @DisplayName("Mode A: Similar Jobs - Should throw ResourceNotFoundException for invalid reference job ID")
    void getSimilarJobs_NotFound_ShouldThrowException() {
        when(jobPostingRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getSimilarJobs(999L, null, PageRequest.of(0, 10)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Job posting not found with id: 999");
    }

    @Test
    @DisplayName("Mode A: Similar Jobs - Should return empty feed when feature flag is disabled")
    void getSimilarJobs_DisabledSwitch_ShouldReturnEmpty() {
        configProperties.setSimilarJobsEnabled(false);

        PageResponse<SimilarJobDto> response = service.getSimilarJobs(1L, null, PageRequest.of(0, 10));

        assertThat(response.getContent()).isEmpty();
        verifyNoInteractions(jobPostingRepository);
    }

    // ---------------------------------------------------------------------------------------------
    // MODE B: ALTERNATIVE OPPORTUNITIES TESTS
    // ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("Mode B: Alternative Opportunities - Should personalize for closed job and candidate skills")
    void getAlternativeOpportunities_ClosedJob_ShouldRecommendAlignedAlternatives() {
        // Setup candidate skills
        Skill javaSkill = new Skill();
        javaSkill.setName("Java");
        UserSkill us1 = UserSkill.builder().user(null).skill(javaSkill).build();

        Skill springSkill = new Skill();
        springSkill.setName("Spring Boot");
        UserSkill us2 = UserSkill.builder().user(null).skill(springSkill).build();

        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1, us2));

        // Setup candidate preferences
        UserJobPreference pref = UserJobPreference.builder()
                .workModes(Set.of("HYBRID"))
                .preferredLocations(Set.of("Hyderabad"))
                .build();
        when(jobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.of(pref));

        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(referenceJob));
        when(jobPostingRepository.findAll()).thenReturn(List.of(referenceJob, similarJob1, similarJob2, closedJob));

        PageResponse<JobRecommendationDto> response = service.getAlternativeOpportunities(
                1L, "CLOSED", testUser, PageRequest.of(0, 10));

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isNotEmpty();

        // Must exclude original job #1 and closed job #4
        assertThat(response.getContent()).noneMatch(j -> j.getJobId().equals(1L));
        assertThat(response.getContent()).noneMatch(j -> j.getJobId().equals(4L));

        JobRecommendationDto topAlt = response.getContent().get(0);
        assertThat(topAlt.getJobId()).isEqualTo(2L);
        assertThat(topAlt.getMatchScore()).isGreaterThanOrEqualTo(65);
        assertThat(topAlt.getExplanation()).contains("Active alternative position matching your");
        assertThat(topAlt.getMatchHighlights()).isNotEmpty();
    }

    @Test
    @DisplayName("Mode B: Alternative Opportunities - Should enforce experience alignment on EXPERIENCE_MISMATCH reason")
    void getAlternativeOpportunities_ExperienceMismatch_ShouldTailorMatch() {
        when(careerIntelligenceServiceProvider.getIfAvailable()).thenReturn(careerIntelligenceService);
        CareerIntelligenceSummaryDto careerSummary = CareerIntelligenceSummaryDto.builder()
                .userId(100L)
                .careerLevel(CareerLevel.MID_LEVEL)
                .build();
        when(careerIntelligenceService.getCareerIntelligenceSummary(100L)).thenReturn(careerSummary);

        when(jobPostingRepository.findById(3L)).thenReturn(Optional.of(similarJob2)); // Senior role reference
        when(jobPostingRepository.findAll()).thenReturn(List.of(referenceJob, similarJob1, similarJob2));

        PageResponse<JobRecommendationDto> response = service.getAlternativeOpportunities(
                3L, "EXPERIENCE_MISMATCH", testUser, PageRequest.of(0, 10));

        assertThat(response.getContent()).isNotEmpty();
        // Mid-level role (Job 1 or Job 2) should be prioritized over senior mismatch
        JobRecommendationDto top = response.getContent().get(0);
        assertThat(top.getExplanation()).contains("Alternative role tailored for your experience level");
    }

    @Test
    @DisplayName("Mode B: Alternative Opportunities - Should exclude jobs already applied to")
    void getAlternativeOpportunities_ShouldExcludeAppliedJobs() {
        JobApplication applied = new JobApplication();
        applied.setJobUrl("https://hyrrapp.com/jobs/2");
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(100L)).thenReturn(List.of(applied));

        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(referenceJob));
        when(jobPostingRepository.findAll()).thenReturn(List.of(referenceJob, similarJob1, similarJob2));

        PageResponse<JobRecommendationDto> response = service.getAlternativeOpportunities(
                1L, "GENERAL", testUser, PageRequest.of(0, 10));

        // Job #2 was applied, so only Job #3 should be present
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getJobId()).isEqualTo(3L);
    }

    @Test
    @DisplayName("Mode B: Alternative Opportunities - Should bar unauthenticated and admin users")
    void getAlternativeOpportunities_SecurityEnforcement() {
        // Unauthenticated
        assertThatThrownBy(() -> service.getAlternativeOpportunities(1L, "GENERAL", null, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class);

        // Admin user
        doThrow(new AccessDeniedException("Administrative accounts are excluded"))
                .when(securityValidator).assertUserNotAdmin(adminUser);

        assertThatThrownBy(() -> service.getAlternativeOpportunities(1L, "GENERAL", adminUser, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrative accounts are excluded");
    }
}
