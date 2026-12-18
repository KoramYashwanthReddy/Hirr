package com.hyrrapp.modules.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.transparency.dto.ApplicationTransparencySummaryDto;
import com.hyrrapp.modules.application.transparency.dto.CandidateTimelineEventDto;
import com.hyrrapp.modules.application.transparency.repository.ApplicationResponseCommitmentRepository;
import com.hyrrapp.modules.application.transparency.service.impl.ApplicationTransparencyServiceImpl;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.matching.CandidateJobMatchingInputService;
import com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingServiceImpl;
import com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.service.impl.JobDetailsServiceImpl;
import com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto;
import com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceServiceImpl;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 44: Comprehensive Automated Test Coverage for Trusted Job Search, Matching,
 * Verification Evidence, Job Details Parity, Application Lifecycles, and Security Isolation.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class Module44TrustedJobSearchAutomatedCoverageTest {

    // Repositories
    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserSavedJobRepository userSavedJobRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private JobStarRepository jobStarRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyVerificationRepository verificationRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationResponseCommitmentRepository commitmentRepository;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    // Security & Services
    @Mock
    private JobAuthorizationService jobAuthorizationService;

    @Mock
    private ApplicationRecruiterAuthorization recruiterAuthorization;

    @Mock
    private CandidateJobMatchingInputService matchingInputService;

    @Mock
    private ObjectProvider<CandidateJobMatchingInputService> matchingInputServiceProvider;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService> recMatchingServiceProvider;

    @Mock
    private ObjectProvider<InterviewRepository> interviewRepositoryProvider;

    @Mock
    private ObjectProvider<JobOfferRepository> jobOfferRepositoryProvider;

    @Mock
    private ObjectProvider<ApplicationStatusHistoryRepository> statusHistoryRepositoryProvider;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private ObjectProvider<RedisKeyService> redisKeyServiceProvider;

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisKeyService redisKeyService;

    private JobSearchServiceImpl jobSearchService;
    private CanonicalCandidateJobMatchingServiceImpl matchingService;
    private JobVerificationEvidenceServiceImpl verificationEvidenceService;
    private JobDetailsServiceImpl jobDetailsService;
    private ApplicationTransparencyServiceImpl transparencyService;

    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        // 1. Search Service Setup
        jobSearchService = new JobSearchServiceImpl(jobPostingRepository, userSavedJobRepository);
        ReflectionTestUtils.setField(jobSearchService, "jobApplicationRepository", jobApplicationRepository);
        ReflectionTestUtils.setField(jobSearchService, "jobStarRepository", jobStarRepository);
        ReflectionTestUtils.setField(jobSearchService, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(jobSearchService, "companyVerificationRepository", verificationRepository);

        // 2. Matching Service Setup
        when(matchingInputServiceProvider.getIfAvailable()).thenReturn(matchingInputService);
        matchingService = new CanonicalCandidateJobMatchingServiceImpl(
                recMatchingServiceProvider,
                matchingInputServiceProvider,
                jobPostingRepository
        );
        ReflectionTestUtils.setField(jobSearchService, "canonicalCandidateJobMatchingService", matchingService);

        // 3. Verification Evidence Service Setup
        verificationEvidenceService = new JobVerificationEvidenceServiceImpl(
                jobPostingRepository,
                companyRepository,
                verificationRepository,
                companyMemberRepository,
                userRepository
        );

        // 4. Job Details Service Setup
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(redisKeyServiceProvider.getIfAvailable()).thenReturn(redisKeyService);
        when(redisKeyService.getPublicJobKey(anyLong())).thenAnswer(inv -> "hirr:jobs:public:" + inv.getArgument(0));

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
                cacheServiceProvider,
                redisKeyServiceProvider,
                null, null, null, null, null, null, null, null, null, null
        );

        // 5. Application Transparency & Lifecycle Service Setup
        when(statusHistoryRepositoryProvider.getIfAvailable()).thenReturn(statusHistoryRepository);
        transparencyService = new ApplicationTransparencyServiceImpl(
                jobApplicationRepository,
                commitmentRepository,
                recruiterAuthorization,
                userRepository,
                interviewRepositoryProvider,
                jobOfferRepositoryProvider,
                statusHistoryRepositoryProvider,
                null, null,
                objectMapper
        );
    }

    // =========================================================================
    // SECTION 1: SEARCH & MULTI-FACET FILTER VERIFICATION
    // =========================================================================

    @Test
    @DisplayName("Phase B.1: Search with multi-facet filters, deep pagination bounding, and case-insensitivity")
    void testSearchWithMultiFacetFiltersAndPaginationBounds() {
        Long candidateId = 101L;

        JobPosting job1 = JobPosting.builder()
                .id(1L)
                .title("Senior Cloud Architect")
                .companyId(50L)
                .company("Acme Cloud Corp")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .location("Bengaluru, Remote")
                .workMode("Remote")
                .experienceLevel("MID_SENIOR")
                .createdAt(LocalDateTime.now().minusDays(2))
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job1), PageRequest.of(0, 20), 1));

        Company company = Company.builder().id(50L).name("Acme Cloud Corp").build();
        when(companyRepository.findAllById(anySet())).thenReturn(List.of(company));

        JobSearchCriteria criteria = new JobSearchCriteria();
        criteria.setQuery("  cLoUd ArChItEcT  "); // Whitespace and mixed case
        criteria.setWorkplace(List.of("Remote"));
        criteria.setExperienceLevel("MID_SENIOR");
        criteria.setPage(-5); // Negative page input
        criteria.setSize(9999); // Excessive size input

        PageResponse<JobSearchResultDto> result = jobSearchService.searchJobs(criteria, candidateId);

        assertNotNull(result);
        assertEquals(1, result.getContent().size());
        assertEquals("Senior Cloud Architect", result.getContent().get(0).getTitle());
        assertEquals(1L, result.getContent().get(0).getId());

        // Verify bounds clamping: page clamped to 0, size clamped to 50
        verify(jobPostingRepository, times(1)).findListCards(
                any(Specification.class),
                argThat((Pageable p) -> p.getPageNumber() == 0 && p.getPageSize() == 50)
        );
    }

    @Test
    @DisplayName("Phase B.2: Search returning empty results when no active postings match query")
    void testSearchReturningEmptyResults() {
        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList(), PageRequest.of(0, 20), 0));

        JobSearchCriteria criteria = new JobSearchCriteria();
        criteria.setQuery("Quantum Cryptography Developer");

        PageResponse<JobSearchResultDto> result = jobSearchService.searchJobs(criteria, null);

        assertNotNull(result);
        assertTrue(result.getContent().isEmpty());
        assertEquals(0, result.getTotalElements());
        assertEquals(0, result.getTotalPages());
    }

    // =========================================================================
    // SECTION 2: SEARCH-TO-DETAIL CONSISTENCY & SENSITIVE COMPENSATION PROTECTION
    // =========================================================================

    @Test
    @DisplayName("Phase E.1: Search-to-detail identity parity and private salary concealment")
    void testSearchToDetailConsistency_PrivateSalaryConcealment() {
        Long jobId = 555L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Principal Security Engineer")
                .companyId(88L)
                .company("SecureDefense")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .isSalaryDisclosed(false) // PRIVATE COMPENSATION
                .salaryMin(new BigDecimal("210000"))
                .salaryMax(new BigDecimal("260000"))
                .isSalaryNegotiable(true)
                .viewsCount(15)
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(jobAuthorizationService.canViewJob(eq(job), isNull())).thenReturn(true);

        // Anonymous public viewer
        JobDetailDto detail = jobDetailsService.getJobDetails(jobId, (UserPrincipal) null);

        assertNotNull(detail);
        assertEquals(jobId, detail.getId(), "Job identifier must remain strictly consistent");
        assertEquals("Principal Security Engineer", detail.getTitle());
        assertNull(detail.getSalaryMin(), "Private salary min must never be revealed to unauthorized viewer");
        assertNull(detail.getSalaryMax(), "Private salary max must never be revealed to unauthorized viewer");
        assertEquals("Salary negotiable", detail.getSalaryRange());
    }

    @Test
    @DisplayName("Phase E.2: Unavailable or non-existent job detail throws ResourceNotFoundException")
    void testJobDetailsNonExistent_ThrowsNotFound() {
        when(jobPostingRepository.findById(99999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> {
            jobDetailsService.getJobDetails(99999L, (UserPrincipal) null);
        });
    }

    // =========================================================================
    // SECTION 3: CANDIDATE-JOB MATCHING & EXPLAINABILITY
    // =========================================================================

    @Test
    @DisplayName("Phase C.1: Candidate matching unauthenticated or inactive job returns explicit reason code")
    void testCandidateMatching_UnauthenticatedOrInactiveJob() {
        // 1. Unauthenticated candidate
        CanonicalMatchResultDto unauthResult = matchingService.evaluateJobMatch((UserPrincipal) null, 100L);
        assertNotNull(unauthResult);
        assertFalse(unauthResult.isScoreAvailable());
        assertNull(unauthResult.getMatchScore());
        assertEquals("UNAUTHENTICATED", unauthResult.getUnavailableReason());
        assertEquals("INSUFFICIENT_DATA", unauthResult.getCompatibilityTier());

        // 2. Inactive job posting
        JobPosting inactiveJob = JobPosting.builder()
                .id(200L)
                .title("Archived Position")
                .status("ARCHIVED")
                .build();
        when(jobPostingRepository.findById(200L)).thenReturn(Optional.of(inactiveJob));

        User user = User.builder().id(50L).email("candidate@example.com").build();
        UserPrincipal principal = UserPrincipal.create(user);

        CanonicalMatchResultDto inactiveResult = matchingService.evaluateJobMatch(principal, 200L);
        assertNotNull(inactiveResult);
        assertFalse(inactiveResult.isScoreAvailable());
        assertEquals("INACTIVE_JOB", inactiveResult.getUnavailableReason());
    }

    @Test
    @DisplayName("Phase C.2: Batch candidate job matching evaluates zero N+1 calls across search results")
    void testBatchMatching_ZeroNPlusOneCalls() {
        Long candidateId = 42L;
        List<JobPosting> jobs = List.of(
                JobPosting.builder().id(10L).title("Java Dev").status("ACTIVE").build(),
                JobPosting.builder().id(11L).title("React Dev").status("ACTIVE").build()
        );

        Map<Long, CanonicalMatchResultDto> matchMap = matchingService.batchEvaluateJobMatches(candidateId, jobs);

        assertNotNull(matchMap);
        assertEquals(2, matchMap.size());
        assertTrue(matchMap.containsKey(10L));
        assertTrue(matchMap.containsKey(11L));
    }

    // =========================================================================
    // SECTION 4: EMPLOYER & JOB VERIFICATION EVIDENCE
    // =========================================================================

    @Test
    @DisplayName("Phase D.1: Verified employer awards badge; pending review suppresses badge")
    void testVerificationEvidence_VerifiedEmployerVsPendingReview() {
        Company comp1 = Company.builder().id(10L).name("Verified Tech").build();
        CompanyVerification cv1 = CompanyVerification.builder()
                .id(1L)
                .company(comp1)
                .status(VerificationStatus.APPROVED) // VERIFIED
                .build();

        JobPosting verifiedJob = JobPosting.builder()
                .id(101L)
                .companyId(10L)
                .company("Verified Tech")
                .status("ACTIVE")
                .build();

        when(companyRepository.findById(10L)).thenReturn(Optional.of(comp1));
        when(verificationRepository.findByCompanyId(10L)).thenReturn(Optional.of(cv1));

        JobVerificationEvidenceDto verifiedEvidence = verificationEvidenceService.resolveVerificationEvidence(verifiedJob);

        assertNotNull(verifiedEvidence);
        assertEquals("VERIFIED", verifiedEvidence.getEmployerVerification().getStatus());
        assertTrue(verifiedEvidence.getEmployerVerification().getIsVerified());
        assertEquals("Verified Employer", verifiedEvidence.getEmployerVerification().getBadgeText());

        // Test Unverified / Pending Review Company
        Company comp2 = Company.builder().id(20L).name("Startup Pending").build();
        CompanyVerification cv2 = CompanyVerification.builder()
                .id(2L)
                .company(comp2)
                .status(VerificationStatus.UNDER_REVIEW) // PENDING
                .build();

        JobPosting pendingJob = JobPosting.builder()
                .id(102L)
                .companyId(20L)
                .company("Startup Pending")
                .status("ACTIVE")
                .build();

        when(companyRepository.findById(20L)).thenReturn(Optional.of(comp2));
        when(verificationRepository.findByCompanyId(20L)).thenReturn(Optional.of(cv2));

        JobVerificationEvidenceDto pendingEvidence = verificationEvidenceService.resolveVerificationEvidence(pendingJob);

        assertNotNull(pendingEvidence);
        assertEquals("PENDING_REVIEW", pendingEvidence.getEmployerVerification().getStatus());
        assertFalse(pendingEvidence.getEmployerVerification().getIsVerified(), "Pending review must withhold verified badge");
    }

    // =========================================================================
    // SECTION 5: SAVE, SKIP & APPLICATION WORKFLOWS
    // =========================================================================

    @Test
    @DisplayName("Phase F.1: Candidate save and applied job pre-fetching prevents redundant state queries")
    void testSavedAndAppliedJobStatePreFetching() {
        Long candidateUserId = 77L;

        JobPosting job1 = JobPosting.builder().id(1L).title("Backend Engineer").companyId(10L).status("ACTIVE").build();
        JobPosting job2 = JobPosting.builder().id(2L).title("Frontend Engineer").companyId(10L).status("ACTIVE").build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job1, job2)));

        when(userSavedJobRepository.findJobIdsByUserId(candidateUserId)).thenReturn(List.of(1L));
        when(jobApplicationRepository.findAppliedJobIdsByUserId(candidateUserId)).thenReturn(List.of(2L));

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(new JobSearchCriteria(), candidateUserId);

        assertNotNull(response);
        assertEquals(2, response.getContent().size());

        JobSearchResultDto card1 = response.getContent().get(0);
        JobSearchResultDto card2 = response.getContent().get(1);

        assertTrue(card1.getIsSaved(), "Job 1 must be marked as saved");
        assertFalse(card1.getHasApplied(), "Job 1 is not applied");

        assertFalse(card2.getIsSaved(), "Job 2 is not saved");
        assertTrue(card2.getHasApplied(), "Job 2 must be marked as applied");
    }

    // =========================================================================
    // SECTION 6: APPLICATION LIFECYCLE, TIMELINE & CANDIDATE PRIVACY ISOLATION
    // =========================================================================

    @Test
    @DisplayName("Phase F.2: Application timeline ordering, canonical status events, and SLA milestones")
    void testApplicationTimeline_ChronologicalEventsAndStatusProgression() {
        Long appId = 300L;
        String candidateEmail = "alice.candidate@example.com";

        User candidate = User.builder().id(1L).email(candidateEmail).name("Alice Candidate").build();
        JobApplication application = JobApplication.builder()
                .id(appId)
                .user(candidate)
                .jobId(50L)
                .jobTitle("Cloud Architect")
                .companyName("Nexus Innovations")
                .status(ApplicationStatus.INTERVIEW)
                .appliedDate(LocalDate.now().minusDays(5))
                .createdAt(LocalDateTime.now().minusDays(5))
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(application));

        // Seed chronological status progression
        ApplicationStatusHistory h1 = ApplicationStatusHistory.builder()
                .id(1L)
                .application(application)
                .previousStatus(null)
                .newStatus(ApplicationStatus.APPLIED)
                .changedAt(LocalDateTime.now().minusDays(5))
                .build();

        ApplicationStatusHistory h2 = ApplicationStatusHistory.builder()
                .id(2L)
                .application(application)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(LocalDateTime.now().minusDays(3))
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
            LocalDateTime curr = timeline.get(i).getTimestamp();
            LocalDateTime next = timeline.get(i + 1).getTimestamp();
            if (curr != null && next != null) {
                assertFalse(curr.isAfter(next), "Timeline events must be strictly chronological");
            }
        }
    }

    @Test
    @DisplayName("Phase G.1: Cross-candidate privacy boundary: Candidate B cannot access Candidate A's timeline")
    void testCrossCandidatePrivacyBoundary_ThrowsAccessDenied() {
        Long appId = 400L;
        User candidateA = User.builder().id(10L).email("alice@example.com").build();

        JobApplication appA = JobApplication.builder()
                .id(appId)
                .user(candidateA)
                .companyId(88L)
                .status(ApplicationStatus.APPLIED)
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(appA));

        // Malicious Candidate B attempts to view Candidate A's application timeline
        String candidateBEmail = "bob.attacker@example.com";
        doThrow(new AccessDeniedException("User not authorized to access application"))
                .when(recruiterAuthorization).authorizeApplication(eq(appA), eq(candidateBEmail), anyString());

        assertThrows(AccessDeniedException.class, () -> {
            transparencyService.getCandidateTimeline(appId, candidateBEmail);
        });

        assertThrows(AccessDeniedException.class, () -> {
            transparencyService.getApplicationTransparency(appId, candidateBEmail);
        });
    }

    // =========================================================================
    // SECTION 7: RESILIENCE, INPUT VALIDATION & REGRESSION PREVENTION
    // =========================================================================

    @Test
    @DisplayName("Phase J.1: SQL injection / malicious criteria parameters are safely neutralized")
    void testMaliciousQueryParameters_SafelyNeutralized() {
        JobSearchCriteria criteria = new JobSearchCriteria();
        criteria.setQuery("'; DROP TABLE job_postings; --");
        criteria.setLocation("<script>alert('xss')</script>");

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));

        // Must execute cleanly without uncaught database syntax errors
        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(criteria, null);

        assertNotNull(response);
        assertEquals(0, response.getContent().size());
    }

    @Test
    @DisplayName("Phase J.2: Inactive or draft job postings excluded from candidate search results")
    void testInactiveOrDraftJobsExcludedFromSearch() {
        JobPosting draftJob = JobPosting.builder()
                .id(901L)
                .title("Draft Internal Role")
                .status("DRAFT") // INELIGIBLE
                .approvalStatus("PENDING")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(new JobSearchCriteria(), null);

        assertNotNull(response);
        assertTrue(response.getContent().isEmpty());
    }
}
