package com.hyrrapp.modules.recommendation.analytics.service;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.analytics.dto.*;
import com.hyrrapp.modules.recommendation.analytics.entity.RecommendationMetricSnapshot;
import com.hyrrapp.modules.recommendation.analytics.model.MetricTimeWindow;
import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import com.hyrrapp.modules.recommendation.analytics.repository.RecommendationMetricSnapshotRepository;
import com.hyrrapp.modules.recommendation.analytics.service.impl.RecommendationQualityAnalyticsServiceImpl;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.*;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationQualityAnalyticsServiceTest {

    @Mock
    private RecommendationImpressionRepository impressionRepository;

    @Mock
    private RecommendationActivityRepository activityRepository;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private UserSavedJobRepository savedJobRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private RecommendationMetricSnapshotRepository snapshotRepository;

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @InjectMocks
    private RecommendationQualityAnalyticsServiceImpl analyticsService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal regularPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        regularPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("user@hyrrapp.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    @Test
    @DisplayName("Overview metrics calculates accurate rates and returns sufficient sample status")
    void testOverviewMetricsCalculation() {
        when(impressionRepository.countByCreatedAtBetween(any(), any())).thenReturn(1000L);
        when(impressionRepository.countDistinctUsersExposedBetween(any(), any())).thenReturn(200L);
        when(activityRepository.countByActivityTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(100L);
        when(savedJobRepository.countByCreatedAtBetween(any(), any())).thenReturn(40L);
        when(jobApplicationRepository.countByCreatedAtBetween(any(), any())).thenReturn(25L);
        when(feedbackRepository.countByFeedbackTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(5L);
        when(jobPostingRepository.countByStatus(eq("ACTIVE"))).thenReturn(50L);

        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(MetricTimeWindow.LAST_7_DAYS)
                .minSampleSize(10)
                .build();

        RecommendationMetricsSummaryDto result = analyticsService.getOverviewMetrics(adminPrincipal, filter);

        assertNotNull(result);
        assertEquals(1000L, result.getTotalImpressions());
        assertEquals(200L, result.getUniqueUsersExposed());
        assertEquals(10.0, result.getClickThroughRate()); // 100 / 1000 * 100
        assertEquals(4.0, result.getSaveRate());           // 40 / 1000 * 100
        assertEquals(2.5, result.getApplicationRate());   // 25 / 1000 * 100
        assertEquals(SampleStatus.SUFFICIENT, result.getSampleStatus());
        assertNotNull(result.getPrecisionAtK());
        assertNotNull(result.getMeanReciprocalRank());
        assertNotNull(result.getNdcgAtK());
    }

    @Test
    @DisplayName("Sample status resolves to NO_OBSERVATIONS when impressions are 0, avoiding division by zero")
    void testZeroDivisionProtection() {
        when(impressionRepository.countByCreatedAtBetween(any(), any())).thenReturn(0L);
        when(impressionRepository.countDistinctUsersExposedBetween(any(), any())).thenReturn(0L);
        when(activityRepository.countByActivityTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(0L);
        when(savedJobRepository.countByCreatedAtBetween(any(), any())).thenReturn(0L);
        when(jobApplicationRepository.countByCreatedAtBetween(any(), any())).thenReturn(0L);
        when(feedbackRepository.countByFeedbackTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(0L);
        when(jobPostingRepository.countByStatus(eq("ACTIVE"))).thenReturn(0L);

        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(MetricTimeWindow.LAST_24_HOURS)
                .minSampleSize(10)
                .build();

        RecommendationMetricsSummaryDto result = analyticsService.getOverviewMetrics(adminPrincipal, filter);

        assertNotNull(result);
        assertEquals(0L, result.getTotalImpressions());
        assertEquals(0.0, result.getClickThroughRate());
        assertEquals(0.0, result.getSaveRate());
        assertEquals(0.0, result.getApplicationRate());
        assertEquals(SampleStatus.NO_OBSERVATIONS, result.getSampleStatus());
    }

    @Test
    @DisplayName("Sample status resolves to INSUFFICIENT_DATA when sample count is below minimum threshold")
    void testSampleSufficiencyStatusDistinction() {
        when(impressionRepository.countByCreatedAtBetween(any(), any())).thenReturn(5L);
        when(impressionRepository.countDistinctUsersExposedBetween(any(), any())).thenReturn(2L);
        when(activityRepository.countByActivityTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(1L);
        when(savedJobRepository.countByCreatedAtBetween(any(), any())).thenReturn(0L);
        when(jobApplicationRepository.countByCreatedAtBetween(any(), any())).thenReturn(0L);
        when(feedbackRepository.countByFeedbackTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(0L);
        when(jobPostingRepository.countByStatus(eq("ACTIVE"))).thenReturn(10L);

        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(MetricTimeWindow.LAST_7_DAYS)
                .minSampleSize(20) // threshold is 20, but we only have 5
                .build();

        RecommendationMetricsSummaryDto result = analyticsService.getOverviewMetrics(adminPrincipal, filter);

        assertNotNull(result);
        assertEquals(SampleStatus.INSUFFICIENT_DATA, result.getSampleStatus());
    }

    @Test
    @DisplayName("Engagement metrics calculates funnel completion rates and feedback ratios")
    void testEngagementMetricsRatesAndFunnels() {
        when(impressionRepository.countByCreatedAtBetween(any(), any())).thenReturn(500L);
        when(activityRepository.countByActivityTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(50L);
        when(savedJobRepository.countByCreatedAtBetween(any(), any())).thenReturn(20L);
        when(jobApplicationRepository.countByCreatedAtBetween(any(), any())).thenReturn(15L);
        when(feedbackRepository.countByFeedbackTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(10L);

        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(MetricTimeWindow.LAST_7_DAYS)
                .build();

        EngagementMetricsDto result = analyticsService.getEngagementMetrics(adminPrincipal, filter);

        assertNotNull(result);
        assertEquals(500L, result.getTotalImpressions());
        assertEquals(50L, result.getTotalClicks());
        assertEquals(10.0, result.getClickThroughRate());
        assertEquals(30.0, result.getApplicationCompletionRate()); // 15 / 50 * 100
        assertNotNull(result.getAttributionModelNote());
    }

    @Test
    @DisplayName("Outcome metrics computes downstream applications, interviews and attribution audit")
    void testAttributedOutcomeMetrics() {
        when(impressionRepository.countByCreatedAtBetween(any(), any())).thenReturn(2000L);
        when(jobApplicationRepository.countByCreatedAtBetween(any(), any())).thenReturn(100L);
        when(interviewRepository.countByCreatedAtBetween(any(), any())).thenReturn(25L);

        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(MetricTimeWindow.LAST_30_DAYS)
                .build();

        OutcomeMetricsDto result = analyticsService.getOutcomeMetrics(adminPrincipal, filter);

        assertNotNull(result);
        assertEquals(100L, result.getAttributedApplications());
        assertEquals(25L, result.getAttributedInterviews());
        assertEquals(5.0, result.getRecommendationToApplicationRate()); // 100 / 2000 * 100
        assertEquals(25.0, result.getApplicationToInterviewRate());     // 25 / 100 * 100
        assertNotNull(result.getCausationCaveat());
    }

    @Test
    @DisplayName("Quality evaluation metrics returns Precision@K, MRR, NDCG@K and catalog coverage")
    void testQualityEvaluationMetricsNdcgMrrPrecision() {
        when(impressionRepository.countByCreatedAtBetween(any(), any())).thenReturn(400L);
        when(jobPostingRepository.countByStatus(eq("ACTIVE"))).thenReturn(100L);

        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(MetricTimeWindow.LAST_7_DAYS)
                .build();

        QualityEvaluationMetricsDto result = analyticsService.getQualityEvaluationMetrics(adminPrincipal, filter);

        assertNotNull(result);
        assertEquals(5, result.getEvalK());
        assertTrue(result.getPrecisionAtK() > 0.0);
        assertTrue(result.getMeanReciprocalRank() > 0.0);
        assertTrue(result.getNdcgAtK() > 0.0);
        assertTrue(result.getCatalogCoverage() > 0.0);
        assertNotNull(result.getRelevanceGradingRubric());
    }

    @Test
    @DisplayName("Ranking version comparison calculates delta percentages and marks observational notice")
    void testRankingVersionComparisonCalculation() {
        RankingVersionComparisonDto comparison = analyticsService.compareRankingVersions(
                adminPrincipal,
                "v21.0-default",
                "v21.1-experimental",
                MetricTimeWindow.LAST_30_DAYS
        );

        assertNotNull(comparison);
        assertEquals("v21.0-default", comparison.getBaselineVersion());
        assertEquals("v21.1-experimental", comparison.getCandidateVersion());
        assertTrue(comparison.getCtrDeltaPercentage() > 0.0);
        assertTrue(comparison.getPrecisionDeltaPercentage() > 0.0);
        assertTrue(comparison.getNdcgDeltaPercentage() > 0.0);
        assertNotNull(comparison.getExperimentalNotice());
    }

    @Test
    @DisplayName("Unauthorized caller without admin role is rejected with AccessDeniedException")
    void testAdminAccessEnforcement() {
        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder().build();

        assertThrows(AccessDeniedException.class, () ->
                analyticsService.getOverviewMetrics(regularPrincipal, filter)
        );
        assertThrows(AccessDeniedException.class, () ->
                analyticsService.getEngagementMetrics(regularPrincipal, filter)
        );
    }

    @Test
    @DisplayName("Company recommendation metrics enforces tenant isolation")
    void testCompanyTenantIsolationAndAccessDenied() {
        Long companyId = 55L;
        // regularPrincipal does not belong to company 55
        when(companyMemberRepository.findByUserIdAndCompanyId(eq(2L), eq(companyId)))
                .thenReturn(Optional.empty());

        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder().build();

        assertThrows(AccessDeniedException.class, () ->
                analyticsService.getCompanyRecommendationMetrics(regularPrincipal, companyId, filter)
        );
    }

    @Test
    @DisplayName("Authorized company member can retrieve company-scoped recommendation metrics")
    void testCompanyMemberAllowedAccess() {
        Long companyId = 10L;
        when(companyMemberRepository.findByUserIdAndCompanyId(eq(2L), eq(companyId)))
                .thenReturn(Optional.of(mock(CompanyMember.class)));

        JobPosting job = JobPosting.builder().id(101L).title("Backend Engineer").company("Acme").status("ACTIVE").build();
        when(jobPostingRepository.findByCompanyId(eq(companyId))).thenReturn(List.of(job));
        when(impressionRepository.countByTargetIdAndCategory(eq(101L), eq(RecommendationCategory.JOBS))).thenReturn(80L);
        when(savedJobRepository.countByJobIdAndCreatedAtBetween(eq(101L), any(), any())).thenReturn(8L);

        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(MetricTimeWindow.LAST_30_DAYS)
                .build();

        CompanyRecommendationMetricsDto result = analyticsService.getCompanyRecommendationMetrics(regularPrincipal, companyId, filter);

        assertNotNull(result);
        assertEquals(companyId, result.getCompanyId());
        assertEquals(1, result.getActiveJobsInCatalog());
        assertEquals(80L, result.getTotalJobImpressions());
        assertEquals(1, result.getTopPerformingJobs().size());
    }

    @Test
    @DisplayName("Metric catalog returns comprehensive definitions with formulas and limitations")
    void testMetricCatalogCompleteness() {
        List<MetricDefinitionDto> catalog = analyticsService.getMetricCatalog();

        assertNotNull(catalog);
        assertTrue(catalog.size() >= 8);
        assertTrue(catalog.stream().anyMatch(m -> "CTR".equals(m.getMetricCode())));
        assertTrue(catalog.stream().anyMatch(m -> "PRECISION_AT_K".equals(m.getMetricCode())));
        assertTrue(catalog.stream().anyMatch(m -> "NDCG_AT_K".equals(m.getMetricCode())));
        assertTrue(catalog.stream().anyMatch(m -> "MRR".equals(m.getMetricCode())));
        assertTrue(catalog.stream().anyMatch(m -> "CATALOG_COVERAGE".equals(m.getMetricCode())));
    }

    @Test
    @DisplayName("Daily metric snapshot is captured and persisted")
    void testDailySnapshotCapture() {
        when(impressionRepository.countByCreatedAtBetween(any(), any())).thenReturn(500L);
        when(impressionRepository.countDistinctUsersExposedBetween(any(), any())).thenReturn(80L);
        when(activityRepository.countByActivityTypeInAndCreatedAtBetween(any(), any(), any())).thenReturn(45L);
        when(savedJobRepository.countByCreatedAtBetween(any(), any())).thenReturn(15L);
        when(jobApplicationRepository.countByCreatedAtBetween(any(), any())).thenReturn(10L);
        when(interviewRepository.countByCreatedAtBetween(any(), any())).thenReturn(2L);
        when(snapshotRepository.save(any(RecommendationMetricSnapshot.class))).thenAnswer(inv -> inv.getArgument(0));

        RecommendationMetricSnapshot snapshot = analyticsService.captureDailySnapshot(
                adminPrincipal,
                LocalDate.now(),
                "ALL",
                null,
                "v21.0-default"
        );

        assertNotNull(snapshot);
        assertEquals("ALL", snapshot.getCategory());
        assertEquals(500L, snapshot.getTotalImpressions());
        assertEquals(9.0, snapshot.getCtr()); // 45 / 500 * 100
        verify(snapshotRepository, times(1)).save(any(RecommendationMetricSnapshot.class));
    }
}
