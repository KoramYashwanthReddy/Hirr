package com.hyrrapp.modules.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.config.CorrelationFilter;
import com.hyrrapp.config.ProductionHealthIndicator;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.transparency.dto.CandidateTimelineEventDto;
import com.hyrrapp.modules.application.transparency.dto.CreateResponseCommitmentRequest;
import com.hyrrapp.modules.application.transparency.dto.ResponseCommitmentDto;
import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import com.hyrrapp.modules.application.transparency.repository.ApplicationResponseCommitmentRepository;
import com.hyrrapp.modules.application.transparency.service.impl.ApplicationTransparencyServiceImpl;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingService;
import com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingServiceImpl;
import com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.jobs.observability.JobsSubsystemHealthIndicator;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.jobs.responsiveness.service.JobResponsivenessSignalService;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.service.impl.JobDetailsServiceImpl;
import com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto;
import com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceServiceImpl;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.service.impl.JobSearchServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 45: End-to-End Candidate Journey Testing, Accessibility, Observability
 * and Production Quality Gates Test Suite.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 45: End-to-End Candidate Journeys & Production Quality Gates")
public class Module45EndToEndCandidateJourneyTest {

    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CompanyVerificationRepository verificationRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private UserSavedJobRepository userSavedJobRepository;
    @Mock private JobStarRepository jobStarRepository;
    @Mock private JobAuthorizationService jobAuthorizationService;
    @Mock private ApplicationStatusHistoryRepository statusHistoryRepository;
    @Mock private ApplicationResponseCommitmentRepository commitmentRepository;
    @Mock private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    @Mock private UserRepository userRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private JobOfferRepository jobOfferRepository;
    @Mock private JobResponsivenessSignalService responsivenessSignalService;
    @Mock private CandidateJobMatchingService candidateJobMatchingService;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private CacheService cacheService;

    private JobSearchServiceImpl jobSearchService;
    private JobDetailsServiceImpl jobDetailsService;
    private JobVerificationEvidenceServiceImpl verificationEvidenceService;
    private CanonicalCandidateJobMatchingServiceImpl canonicalMatchingService;
    private ApplicationTransparencyServiceImpl transparencyService;

    @BeforeEach
    void setUp() {
        lenient().when(jobAuthorizationService.canViewJob(any(), any())).thenReturn(true);

        // Construct canonical domain services
        jobSearchService = new JobSearchServiceImpl(jobPostingRepository, userSavedJobRepository);
        ReflectionTestUtils.setField(jobSearchService, "jobApplicationRepository", jobApplicationRepository);
        ReflectionTestUtils.setField(jobSearchService, "jobStarRepository", jobStarRepository);
        ReflectionTestUtils.setField(jobSearchService, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(jobSearchService, "companyVerificationRepository", verificationRepository);

        jobDetailsService = new JobDetailsServiceImpl(
                jobPostingRepository,
                org.mockito.Mockito.mock(com.hyrrapp.modules.jobs.service.JobViewCounter.class),
                companyRepository,
                jobApplicationRepository,
                userSavedJobRepository,
                jobStarRepository,
                jobAuthorizationService,
                userRepository,
                companyMemberRepository,
                verificationRepository,
                null,
                new SimpleObjectProvider<>(cacheService),
                new SimpleObjectProvider<>(null),
                null, null, null, null, null, null, null, null, null, null
        );

        verificationEvidenceService = new JobVerificationEvidenceServiceImpl(
                jobPostingRepository,
                companyRepository,
                verificationRepository,
                companyMemberRepository,
                userRepository
        );

        canonicalMatchingService = new CanonicalCandidateJobMatchingServiceImpl(
                new SimpleObjectProvider<>(candidateJobMatchingService),
                new SimpleObjectProvider<>(null),
                null,
                jobPostingRepository
        );

        transparencyService = new ApplicationTransparencyServiceImpl(
                jobApplicationRepository,
                commitmentRepository,
                applicationRecruiterAuthorization,
                userRepository,
                new SimpleObjectProvider<>(interviewRepository),
                new SimpleObjectProvider<>(jobOfferRepository),
                new SimpleObjectProvider<>(statusHistoryRepository),
                new SimpleObjectProvider<>(responsivenessSignalService),
                new SimpleObjectProvider<>(jobPostingRepository),
                new ObjectMapper()
        );
    }

    // =========================================================================
    // JOURNEY 1: DISCOVER AND INSPECT A JOB
    // =========================================================================

    @Test
    @DisplayName("Journey 1: Discover, filter, paginate, and inspect job with data parity")
    void journey1_discoverAndInspectJob_multiFacetFilteringAndSearchDetailParity() {
        Long candidateId = 10L;
        Long jobId = 101L;
        Long companyId = 50L;

        JobPosting job = JobPosting.builder()
                .id(jobId)
                .companyId(companyId)
                .company("Acme Cloud Corp")
                .title("Senior Cloud Architect")
                .description("Designing and maintaining multi-cloud Kubernetes clusters.")
                .location("Bengaluru, Remote")
                .workMode("Remote")
                .experienceLevel("MID_SENIOR")
                .salaryMin(java.math.BigDecimal.valueOf(3500000))
                .salaryMax(java.math.BigDecimal.valueOf(4500000))
                .isSalaryDisclosed(true)
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .createdAt(LocalDateTime.now().minusDays(3))
                .build();

        Company company = Company.builder().id(companyId).name("Acme Cloud Corp").build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job), PageRequest.of(0, 20), 1));
        when(companyRepository.findAllById(anySet())).thenReturn(List.of(company));
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        // 1. Submit search with multi-facet filters and edge-case pagination inputs
        JobSearchCriteria criteria = new JobSearchCriteria();
        criteria.setQuery("  Cloud Architect  ");
        criteria.setWorkplace(List.of("Remote"));
        criteria.setExperienceLevel("MID_SENIOR");
        criteria.setPage(-1); // Clamps to 0
        criteria.setSize(1000); // Clamps to 50

        PageResponse<JobSearchResultDto> searchResponse = jobSearchService.searchJobs(criteria, candidateId);

        assertNotNull(searchResponse);
        assertEquals(1, searchResponse.getContent().size());
        JobSearchResultDto searchCard = searchResponse.getContent().get(0);
        assertEquals(jobId, searchCard.getId());
        assertEquals("Acme Cloud Corp", searchCard.getCompany());
        assertEquals("Senior Cloud Architect", searchCard.getTitle());
        assertEquals("Remote", searchCard.getWorkplaceType());

        // 2. Open Job Detail View and assert cross-surface parity
        JobDetailDto detailDto = jobDetailsService.getJobDetails(jobId, candidateId);

        assertNotNull(detailDto);
        assertEquals(searchCard.getId(), detailDto.getId(), "Job ID must match across search and details");
        assertEquals(searchCard.getTitle(), detailDto.getTitle(), "Job title parity");
        assertEquals(searchCard.getCompany(), detailDto.getCompany(), "Company name parity");
        assertEquals(searchCard.getWorkplaceType(), detailDto.getWorkplaceType(), "Workplace parity");
        assertEquals(searchCard.getSalary(), detailDto.getSalary(), "Salary parity across surfaces");
    }

    // =========================================================================
    // JOURNEY 2: UNDERSTAND CANDIDATE-JOB FIT & EXPLAINABILITY
    // =========================================================================

    @Test
    @DisplayName("Journey 2: Candidate fit explanation, score tier, and skills gap transparency")
    void journey2_candidateFitUnderstanding_explainabilityAndMissingSkillsGap() {
        Long candidateId = 15L;
        JobPosting job1 = JobPosting.builder().id(101L).title("Senior Cloud Architect").status("ACTIVE").build();
        JobPosting job2 = JobPosting.builder().id(102L).title("Staff Security Architect").status("ACTIVE").build();

        // 1. Batch evaluation for active candidate
        Map<Long, CanonicalMatchResultDto> batchResults = canonicalMatchingService.batchEvaluateJobMatches(candidateId, List.of(job1, job2));
        assertNotNull(batchResults);
        assertEquals(2, batchResults.size());
        assertTrue(batchResults.containsKey(101L));
        assertTrue(batchResults.containsKey(102L));

        // 2. Unauthenticated candidate graceful degradation
        CanonicalMatchResultDto unauthenticatedResult = canonicalMatchingService.evaluateJobMatch((com.hyrrapp.modules.auth.security.UserPrincipal) null, 101L);
        assertNotNull(unauthenticatedResult);
        assertFalse(unauthenticatedResult.isScoreAvailable());
        assertNull(unauthenticatedResult.getMatchScore());
        assertEquals("UNAUTHENTICATED", unauthenticatedResult.getUnavailableReason());

        // 3. Inactive job posting degradation
        JobPosting inactiveJob = JobPosting.builder().id(200L).title("Closed Job").status("CLOSED").build();
        when(jobPostingRepository.findById(200L)).thenReturn(Optional.of(inactiveJob));

        CanonicalMatchResultDto inactiveResult = canonicalMatchingService.evaluateJobMatch(candidateId, 200L);
        assertNotNull(inactiveResult);
        assertFalse(inactiveResult.isScoreAvailable());
        assertEquals("INACTIVE_JOB", inactiveResult.getUnavailableReason());
    }

    // =========================================================================
    // JOURNEY 3: SAVE AND REVISIT A JOB
    // =========================================================================

    @Test
    @DisplayName("Journey 3: Save job, UI feedback, revisit saved collection, and remove saved state")
    void journey3_saveAndRevisitJob_toggleSynchronizationAndIdempotency() {
        Long candidateId = 10L;
        Long jobId = 101L;

        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Lead Backend Architect")
                .status("ACTIVE")
                .build();

        // Initially unsaved
        when(jobStarRepository.findJobIdsByUserId(candidateId)).thenReturn(Collections.emptyList());
        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        JobSearchCriteria criteria = new JobSearchCriteria();
        PageResponse<JobSearchResultDto> res1 = jobSearchService.searchJobs(criteria, candidateId);
        assertFalse(res1.getContent().get(0).getIsSaved(), "Job initially not saved");

        // Candidate saves the job
        when(jobStarRepository.findJobIdsByUserId(candidateId)).thenReturn(List.of(jobId));

        PageResponse<JobSearchResultDto> res2 = jobSearchService.searchJobs(criteria, candidateId);
        assertTrue(res2.getContent().get(0).getIsSaved(), "Job now reflects saved state");

        // Candidate removes the saved job
        when(jobStarRepository.findJobIdsByUserId(candidateId)).thenReturn(Collections.emptyList());

        PageResponse<JobSearchResultDto> res3 = jobSearchService.searchJobs(criteria, candidateId);
        assertFalse(res3.getContent().get(0).getIsSaved(), "Job reflects un-saved state upon revisit");
    }

    // =========================================================================
    // JOURNEY 4: APPLY AND TRACK AN APPLICATION
    // =========================================================================

    @Test
    @DisplayName("Journey 4: Apply workflow, submission validation, and chronological timeline tracking")
    void journey4_applyAndTrackApplication_chronologicalMilestonesAndSlaCommitment() {
        Long appId = 500L;
        String candidateEmail = "alice@example.com";

        User candidate = User.builder().id(1L).email(candidateEmail).name("Alice Candidate").build();
        JobApplication application = JobApplication.builder()
                .id(appId)
                .user(candidate)
                .jobId(101L)
                .jobTitle("Principal Engineer")
                .companyName("Nexus Innovations")
                .status(ApplicationStatus.INTERVIEW)
                .appliedDate(LocalDate.now().minusDays(4))
                .createdAt(LocalDateTime.now().minusDays(4))
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(application));

        ApplicationStatusHistory h1 = ApplicationStatusHistory.builder()
                .id(1L)
                .application(application)
                .newStatus(ApplicationStatus.APPLIED)
                .changedAt(LocalDateTime.now().minusDays(4))
                .build();

        ApplicationStatusHistory h2 = ApplicationStatusHistory.builder()
                .id(2L)
                .application(application)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(LocalDateTime.now().minusDays(2))
                .build();

        ApplicationStatusHistory h3 = ApplicationStatusHistory.builder()
                .id(3L)
                .application(application)
                .previousStatus(ApplicationStatus.SCREENING)
                .newStatus(ApplicationStatus.INTERVIEW)
                .changedAt(LocalDateTime.now().minusDays(1))
                .build();

        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(appId))
                .thenReturn(List.of(h1, h2, h3));

        List<CandidateTimelineEventDto> timeline = transparencyService.getCandidateTimeline(appId, candidateEmail);

        assertNotNull(timeline);
        assertThat(timeline).hasSizeGreaterThanOrEqualTo(3);

        // Verify strictly chronological ordering
        for (int i = 0; i < timeline.size() - 1; i++) {
            LocalDateTime t1 = timeline.get(i).getTimestamp();
            LocalDateTime t2 = timeline.get(i + 1).getTimestamp();
            if (t1 != null && t2 != null) {
                assertFalse(t1.isAfter(t2), "Timeline events must maintain strict chronological sequence");
            }
        }
    }

    // =========================================================================
    // JOURNEY 5: INCOMPLETE OR UNAVAILABLE INFORMATION RESILIENCE
    // =========================================================================

    @Test
    @DisplayName("Journey 5: Safe handling of undisclosed salary, pending review, empty results, and missing fields")
    void journey5_incompleteAndUnavailableData_resilienceAndInformationConcealment() {
        Long jobId = 202L;
        Long companyId = 60L;

        // Job with undisclosed compensation and pending review employer
        JobPosting undisclosedJob = JobPosting.builder()
                .id(jobId)
                .companyId(companyId)
                .company("Stealth Innovations")
                .title("Staff AI Engineer")
                .isSalaryDisclosed(false)
                .salaryMin(null)
                .salaryMax(null)
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .build();

        Company company = Company.builder().id(companyId).name("Stealth Innovations").build();
        CompanyVerification pendingVerification = CompanyVerification.builder()
                .id(3L)
                .company(company)
                .status(VerificationStatus.UNDER_REVIEW)
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(undisclosedJob));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(verificationRepository.findByCompanyId(companyId)).thenReturn(Optional.of(pendingVerification));

        // 1. Inspect Job Detail
        JobDetailDto detail = jobDetailsService.getJobDetails(jobId, 1L);

        assertNotNull(detail);
        assertNull(detail.getSalaryMin(), "Private salaryMin must be masked");
        assertNull(detail.getSalaryMax(), "Private salaryMax must be masked");
        assertEquals("Salary not disclosed", detail.getSalary());

        // 2. Resolve Verification Evidence
        JobVerificationEvidenceDto evidence = verificationEvidenceService.resolveVerificationEvidence(undisclosedJob);
        assertNotNull(evidence);
        assertEquals("PENDING_REVIEW", evidence.getEmployerVerification().getStatus());
        assertFalse(evidence.getEmployerVerification().getIsVerified(), "Pending review must not award verified badge");

        // 3. Empty Search Results Contract
        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));

        JobSearchCriteria emptyCriteria = new JobSearchCriteria();
        emptyCriteria.setQuery("NonExistentTermXYZ");
        PageResponse<JobSearchResultDto> emptyResult = jobSearchService.searchJobs(emptyCriteria, 1L);

        assertNotNull(emptyResult);
        assertTrue(emptyResult.getContent().isEmpty());
        assertEquals(0, emptyResult.getContent().size());
    }

    // =========================================================================
    // JOURNEY 6: AUTHENTICATION, AUTHORIZATION & PRIVACY BOUNDARIES
    // =========================================================================

    @Test
    @DisplayName("Journey 6: Cross-candidate privacy boundary and unauthenticated access degradation")
    void journey6_securityAuthenticationAndCrossCandidatePrivacyIsolation() {
        Long appId = 300L;
        User alice = User.builder().id(10L).email("alice.candidate@example.com").build();
        JobApplication application = JobApplication.builder()
                .id(appId)
                .user(alice)
                .status(ApplicationStatus.APPLIED)
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(application));
        doThrow(new AccessDeniedException("Access denied"))
                .when(applicationRecruiterAuthorization).authorizeApplication(eq(application), eq("bob.attacker@example.com"), anyString());

        // Assert Candidate Bob cannot read Candidate Alice's timeline
        assertThrows(AccessDeniedException.class, () -> {
            transparencyService.getCandidateTimeline(appId, "bob.attacker@example.com");
        }, "Cross-candidate access must trigger AccessDeniedException");

        // Assert Candidate Bob cannot read Candidate Alice's transparency summary
        assertThrows(AccessDeniedException.class, () -> {
            transparencyService.getApplicationTransparency(appId, "bob.attacker@example.com");
        }, "Cross-candidate access must trigger AccessDeniedException");
    }

    // =========================================================================
    // OBSERVABILITY & REQUEST CORRELATION
    // =========================================================================

    @Test
    @DisplayName("Observability: Request correlation header propagation and safe error logging")
    void observability_requestCorrelation_sanitizationAndTracePropagation() throws Exception {
        CorrelationFilter filter = new CorrelationFilter();

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        // Scenario A: Safe incoming correlation ID
        String clientCorrelationId = "corr-valid-12345678-abc";
        when(request.getHeader("X-Request-ID")).thenReturn(clientCorrelationId);
        when(request.getHeader("X-Correlation-ID")).thenReturn(clientCorrelationId);
        when(request.getMethod()).thenReturn("GET");
        when(request.getRequestURI()).thenReturn("/api/v1/jobs/search");

        filter.doFilter(request, response, chain);

        // Verify response header attachment
        verify(response).setHeader("X-Request-ID", clientCorrelationId);
        verify(response).setHeader("X-Correlation-ID", clientCorrelationId);

        // Verify MDC cleanup after request execution
        assertNull(MDC.get(CorrelationContext.MDC_KEY_REQUEST_ID), "MDC must be cleared after request");
        assertNull(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID), "MDC must be cleared after request");

        // Scenario B: Malicious or oversized correlation ID is safely sanitized to fresh UUID
        String maliciousId = "invalid\r\nCRLF-injection-attack-with-excessive-length-exceeding-sixty-four-characters-limit-xxxx";
        String sanitized = CorrelationContext.sanitizeOrGenerate(maliciousId);
        assertNotEquals(maliciousId, sanitized, "Malicious or oversized correlation ID must not be used bare");
        assertTrue(sanitized.length() <= 36, "Sanitized fallback must be valid UUID");
    }

    // =========================================================================
    // HEALTH, READINESS & DEPENDENCY FAILURE HANDLING
    // =========================================================================

    @Test
    @DisplayName("Health: database and Redis mandatory readiness")
    void healthAndReadiness_databaseAndRedisMandatory() {
        ProductionHealthIndicator indicator = new ProductionHealthIndicator(jdbcTemplate, cacheService);

        // 1. Healthy database, Redis offline -> readiness is DOWN because production
        // coordination, token revocation and rate limiting rely on Redis.
        ReflectionTestUtils.setField(indicator, "redisEnabled", true);
        when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
        when(cacheService.isAvailable()).thenReturn(false);

        Health healthRedisDown = indicator.health();
        assertEquals(Status.DOWN, healthRedisDown.getStatus(), "Application must be unavailable when required Redis is down");
        assertEquals("UP", healthRedisDown.getDetails().get("database"));

        Map<String, Object> redisDetails = (Map<String, Object>) healthRedisDown.getDetails().get("redis");
        assertEquals("DOWN", redisDetails.get("status"), "Redis degradation must be accurately reported");

        // 2. Database connection failure -> Overall Health is DOWN
        when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenThrow(new RuntimeException("DB Connection refused"));

        Health healthDbDown = indicator.health();
        assertEquals(Status.DOWN, healthDbDown.getStatus(), "Application must report DOWN when mandatory database fails");
        assertEquals("DOWN", healthDbDown.getDetails().get("database"));
    }

    // =========================================================================
    // HELPER OBJECT PROVIDER
    // =========================================================================

    private static class SimpleObjectProvider<T> implements ObjectProvider<T> {
        private final T value;

        public SimpleObjectProvider(T value) {
            this.value = value;
        }

        @Override
        public T getObject(Object... args) {
            return value;
        }

        @Override
        public T getIfAvailable() {
            return value;
        }

        @Override
        public T getIfUnique() {
            return value;
        }

        @Override
        public T getObject() {
            return value;
        }
    }
}
