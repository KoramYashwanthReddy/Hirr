package com.hyrrapp.modules.performance;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.performance.BenchmarkExecutionService;
import com.hyrrapp.common.performance.BenchmarkResult;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingService;
import com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.jobs.responsiveness.dto.HistoricalResponsivenessEvidenceDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponsivenessSnapshot;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentLifecycleStatus;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import com.hyrrapp.modules.jobs.responsiveness.enums.PublicDisplayMode;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceSufficiency;
import com.hyrrapp.modules.jobs.responsiveness.repository.RecruiterResponsivenessSnapshotRepository;
import com.hyrrapp.modules.jobs.responsiveness.service.RecruiterResponseCommitmentService;
import com.hyrrapp.modules.jobs.responsiveness.service.impl.JobResponsivenessSignalServiceImpl;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.service.impl.JobDetailsServiceImpl;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.service.impl.JobSearchServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class Module43PerformanceAndQueryOptimizationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private com.hyrrapp.modules.jobs.service.JobViewCounter viewCounter;

    @Mock
    private UserSavedJobRepository userSavedJobRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private JobStarRepository jobStarRepository;

    @Mock
    private CanonicalCandidateJobMatchingService matchingService;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyVerificationRepository verificationRepository;

    @Mock
    private RecruiterResponsivenessSnapshotRepository snapshotRepository;

    @Mock
    private RecruiterResponseCommitmentService commitmentService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobAuthorizationService jobAuthorizationService;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private ObjectProvider<RedisKeyService> redisKeyServiceProvider;

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisKeyService redisKeyService;

    private JobSearchServiceImpl jobSearchService;
    private JobResponsivenessSignalServiceImpl responsivenessService;
    private JobDetailsServiceImpl jobDetailsService;
    private BenchmarkExecutionService benchmarkService;

    @BeforeEach
    void setUp() {
        jobSearchService = new JobSearchServiceImpl(jobPostingRepository, userSavedJobRepository);
        ReflectionTestUtils.setField(jobSearchService, "jobApplicationRepository", jobApplicationRepository);
        ReflectionTestUtils.setField(jobSearchService, "jobStarRepository", jobStarRepository);
        ReflectionTestUtils.setField(jobSearchService, "canonicalCandidateJobMatchingService", matchingService);
        ReflectionTestUtils.setField(jobSearchService, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(jobSearchService, "companyVerificationRepository", verificationRepository);

        responsivenessService = new JobResponsivenessSignalServiceImpl(
                jobPostingRepository,
                companyRepository,
                commitmentService,
                jobApplicationRepository,
                null,
                snapshotRepository
        );

        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(redisKeyServiceProvider.getIfAvailable()).thenReturn(redisKeyService);
        when(redisKeyService.getPublicJobKey(anyLong())).thenAnswer(inv -> "hirr:jobs:detail:" + inv.getArgument(0));

        jobDetailsService = new JobDetailsServiceImpl(
                jobPostingRepository,
                viewCounter,
                companyRepository,
                null, null, null,
                jobAuthorizationService,
                userRepository,
                null, null, null,
                cacheServiceProvider,
                redisKeyServiceProvider,
                null, null, null, null, null, null, null, null, null, null
        );

        benchmarkService = new BenchmarkExecutionService();
    }

    @Test
    @DisplayName("Module 43: Zero N+1 query batching during multi-card job search pagination")
    void testJobSearchBatching_ZeroNPlusOneQueries() {
        Long candidateUserId = 42L;

        // Simulate 20 job postings in search results from 3 distinct companies
        List<JobPosting> jobs = new ArrayList<>();
        for (long i = 1; i <= 20; i++) {
            long compId = 100L + (i % 3);
            JobPosting j = JobPosting.builder()
                    .id(i)
                    .title("Engineer " + i)
                    .companyId(compId)
                    .company("Company " + compId)
                    .status("ACTIVE")
                    .createdAt(LocalDateTime.now())
                    .build();
            jobs.add(j);
        }

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(jobs, PageRequest.of(0, 20), 20));

        when(jobStarRepository.findJobIdsByUserId(candidateUserId)).thenReturn(List.of(1L, 2L));
        when(userSavedJobRepository.findJobIdsByUserId(candidateUserId)).thenReturn(List.of(2L, 3L));
        when(jobApplicationRepository.findAppliedJobIdsByUserId(candidateUserId)).thenReturn(List.of(5L));

        when(matchingService.batchEvaluateJobMatches(eq(candidateUserId), anyList()))
                .thenReturn(Map.of(
                        1L, CanonicalMatchResultDto.builder().matchScore(92.0).scoreAvailable(true).build(),
                        2L, CanonicalMatchResultDto.builder().matchScore(85.0).scoreAvailable(true).build()
                ));

        Company c100 = Company.builder().id(100L).name("Company 100").build();
        Company c101 = Company.builder().id(101L).name("Company 101").build();
        Company c102 = Company.builder().id(102L).name("Company 102").build();
        when(companyRepository.findAllById(anySet())).thenReturn(List.of(c100, c101, c102));

        CompanyVerification v1 = CompanyVerification.builder().id(10L).company(c100).status(VerificationStatus.APPROVED).build();
        when(verificationRepository.findByCompanyIdIn(anySet())).thenReturn(List.of(v1));

        JobSearchCriteria criteria = new JobSearchCriteria();
        criteria.setPage(0);
        criteria.setSize(20);

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(criteria, candidateUserId);

        assertNotNull(response);
        assertEquals(20, response.getContent().size());

        // STRICT N+1 VERIFICATION: Exactly 1 batch query per resource, NEVER 20 individual queries
        verify(userSavedJobRepository, times(1)).findJobIdsByUserId(candidateUserId);
        verify(jobStarRepository, times(1)).findJobIdsByUserId(candidateUserId);
        verify(jobApplicationRepository, times(1)).findAppliedJobIdsByUserId(candidateUserId);
        verify(matchingService, times(1)).batchEvaluateJobMatches(eq(candidateUserId), anyList());
        verify(companyRepository, times(1)).findAllById(anySet());
        verify(verificationRepository, times(1)).findByCompanyIdIn(anySet());
    }

    @Test
    @DisplayName("Module 43: Snapshot caching bypasses expensive historical application scans")
    void testResponsivenessSnapshotCaching_BypassesRawApplicationScan() {
        Long jobId = 200L;
        Long companyId = 50L;

        JobPosting job = JobPosting.builder()
                .id(jobId)
                .companyId(companyId)
                .company("Acme Enterprise")
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(commitmentService.resolveEffectiveCommitmentEntity(jobId, companyId)).thenReturn(Optional.empty());

        // Pre-computed snapshot valid for 6 hours
        RecruiterResponsivenessSnapshot cachedSnapshot = RecruiterResponsivenessSnapshot.builder()
                .id(1L)
                .jobId(jobId)
                .companyId(companyId)
                .observationWindowDays(180)
                .totalApplicationsObserved(15)
                .eligibleApplicationsCount(15)
                .respondedApplicationsCount(14)
                .unansweredApplicationsCount(1)
                .withdrawnApplicationsCount(0)
                .responseRatePct(new BigDecimal("93.30"))
                .medianResponseDays(new BigDecimal("2.50"))
                .evidenceSufficiency(ResponsivenessEvidenceSufficiency.SUFFICIENT_EVIDENCE)
                .publicDisplayMode(PublicDisplayMode.FULL_DISPLAY)
                .isPubliclyDisplayable(true)
                .expiresAt(LocalDateTime.now().plusHours(4))
                .build();

        when(snapshotRepository.findValidSnapshotForJob(eq(jobId), anyInt(), any(LocalDateTime.class)))
                .thenReturn(Optional.of(cachedSnapshot));

        JobResponsivenessSignalDto signal = responsivenessService.resolveJobResponsivenessSignal(jobId);

        assertNotNull(signal);
        assertTrue(signal.getHasHistoricalEvidence());
        assertEquals(93.3, signal.getHistoricalEvidence().getHistoricalResponseRatePct());
        assertEquals(2.5, signal.getHistoricalEvidence().getMedianResponseDays());

        // Zero raw application queries executed when snapshot is warm
        verify(jobApplicationRepository, never()).findByJobId(eq(jobId), any(Pageable.class));
        verify(jobApplicationRepository, never()).findByCompanyId(anyLong(), any(Pageable.class));
    }

    @Test
    @DisplayName("Module 43: Responsiveness historical fallback query is safely bounded with PageRequest(0, 100)")
    void testResponsivenessFallback_SafelyBounded() {
        Long companyId = 88L;
        RecruiterResponseCommitment commitment = RecruiterResponseCommitment.builder()
                .id(1L)
                .companyId(companyId)
                .scope(CommitmentScope.COMPANY)
                .expectedDurationValue(3)
                .expectedDurationUnit(CommitmentDurationUnit.CALENDAR_DAYS)
                .status(CommitmentLifecycleStatus.ACTIVE)
                .effectiveFrom(LocalDateTime.now().minusDays(10))
                .build();

        when(snapshotRepository.findValidSnapshotForCompany(eq(companyId), anyInt(), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());

        // Empty fallback returned
        when(jobApplicationRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));

        HistoricalResponsivenessEvidenceDto evidence =
                responsivenessService.computeHistoricalEvidence(companyId, null, commitment);

        assertNotNull(evidence);
        assertFalse(evidence.getHasSufficientEvidence());

        // Verify pageable is bounded to 100 max
        verify(jobApplicationRepository, times(1)).findByCompanyId(eq(companyId), eq(PageRequest.of(0, 100)));
    }

    @Test
    @DisplayName("Module 43: Filter summary caching and cache invalidation")
    void testFilterSummaryCachingAndInvalidation() {
        Long companyId = 77L;

        JobPosting job1 = JobPosting.builder().id(1L).companyId(companyId).status("ACTIVE").location("Remote").build();
        JobPosting job2 = JobPosting.builder().id(2L).companyId(companyId).status("ACTIVE").location("Hybrid").build();

        when(jobPostingRepository.findByCompanyId(companyId)).thenReturn(List.of(job1, job2));

        // 1. Initial call populates in-memory cache
        JobSearchFilterSummaryDto first = jobSearchService.getFilterSummary(companyId);
        assertNotNull(first);
        assertEquals(2, first.getTotalActiveJobs());
        verify(jobPostingRepository, times(1)).findByCompanyId(companyId);

        // 2. Second call hits cache (no DB query)
        JobSearchFilterSummaryDto cached = jobSearchService.getFilterSummary(companyId);
        assertNotNull(cached);
        assertEquals(2, cached.getTotalActiveJobs());
        verify(jobPostingRepository, times(1)).findByCompanyId(companyId); // Still 1

        // 3. Invalidate cache
        jobSearchService.evictSearchCache();

        // 4. Third call misses cache and re-queries DB
        JobSearchFilterSummaryDto refreshed = jobSearchService.getFilterSummary(companyId);
        assertNotNull(refreshed);
        assertEquals(2, refreshed.getTotalActiveJobs());
        verify(jobPostingRepository, times(2)).findByCompanyId(companyId); // Incremented to 2
    }

    @Test
    @DisplayName("Module 43: Public job details cache prevents private compensation disclosure")
    void testPublicJobDetailsCaching_PreservesPrivacyBoundary() {
        Long jobId = 333L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Staff Data Engineer")
                .companyId(10L)
                .company("FinTech Corp")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .isSalaryDisclosed(false) // PRIVATE COMPENSATION
                .salaryMin(new BigDecimal("180000"))
                .salaryMax(new BigDecimal("220000"))
                .isSalaryNegotiable(true)
                .viewsCount(10)
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(jobAuthorizationService.canViewJob(eq(job), isNull())).thenReturn(true);
        when(cacheService.isAvailable()).thenReturn(true);
        when(cacheService.get(anyString(), eq(JobDetailDto.class))).thenReturn(Optional.empty());

        // Anonymous viewer (principal == null)
        JobDetailDto publicDto = jobDetailsService.getJobDetails(jobId, (UserPrincipal) null);

        assertNotNull(publicDto);
        assertNull(publicDto.getSalaryMin(), "Private salary min must never be revealed publicly");
        assertNull(publicDto.getSalaryMax(), "Private salary max must never be revealed publicly");
        assertEquals("Salary negotiable", publicDto.getSalaryRange());

        // Verify that the cached payload saved to Redis does NOT contain private numbers
        verify(cacheService, times(1)).set(
                eq("hirr:jobs:detail:333"),
                argThat((JobDetailDto dto) -> dto.getSalaryMin() == null && dto.getSalaryMax() == null),
                eq(300L)
        );
    }

    @Test
    @DisplayName("Module 43: Passive view tracking failure does not break primary request (Graceful Degradation)")
    void testPassiveViewTrackingFailure_GracefulDegradation() {
        Long jobId = 444L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Reliability Engineer")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .isSalaryDisclosed(true)
                .viewsCount(50)
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(jobAuthorizationService.canViewJob(eq(job), isNull())).thenReturn(true);

        // The asynchronous counter boundary is unavailable.
        doThrow(new QueryTimeoutException("Database connection timed out during view update"))
                .when(viewCounter).increment(jobId);

        // Must still succeed gracefully without throwing exception to candidate
        JobDetailDto dto = jobDetailsService.getJobDetails(jobId, (UserPrincipal) null);

        assertNotNull(dto);
        assertEquals("Reliability Engineer", dto.getTitle());
        verify(viewCounter).increment(jobId);
    }

    @Test
    @DisplayName("Module 43: Enterprise In-Memory Benchmark harness throughput and SLO compliance")
    void testInMemoryBenchmarkHarness_MeetsSlo() {
        BenchmarkResult jsonBench = benchmarkService.benchmarkJsonSerialization(100, 2);
        assertNotNull(jsonBench);
        assertEquals(0.0, jsonBench.getErrorRatePercent());
        assertTrue(jsonBench.isMeetsSloThreshold(), "JSON serialization P95 must meet SLO threshold (< 5ms)");

        BenchmarkResult formBench = benchmarkService.benchmarkDynamicFormValidation(100, 2);
        assertNotNull(formBench);
        assertEquals(0.0, formBench.getErrorRatePercent());
        assertTrue(formBench.isMeetsSloThreshold(), "Form validation P95 must meet SLO threshold (< 2ms)");

        BenchmarkResult searchBench = benchmarkService.benchmarkJobSearchFiltering(100, 2);
        assertNotNull(searchBench);
        assertEquals(0.0, searchBench.getErrorRatePercent());
        assertTrue(searchBench.isMeetsSloThreshold(), "In-memory job search filtering P95 must meet SLO threshold (< 10ms)");
    }
}
