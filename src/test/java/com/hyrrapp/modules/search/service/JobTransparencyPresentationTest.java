package com.hyrrapp.modules.search.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingService;
import com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.jobs.compensation.JobCompensationServiceImpl;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.service.impl.JobSearchServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobTransparencyPresentationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserSavedJobRepository userSavedJobRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyVerificationRepository companyVerificationRepository;

    @Mock
    private CanonicalCandidateJobMatchingService canonicalCandidateJobMatchingService;

    @InjectMocks
    private JobSearchServiceImpl jobSearchService;

    private JobCompensationServiceImpl compensationService;

    @BeforeEach
    void setUp() {
        compensationService = new JobCompensationServiceImpl();
        ReflectionTestUtils.setField(jobSearchService, "jobCompensationService", compensationService);
        ReflectionTestUtils.setField(jobSearchService, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(jobSearchService, "companyVerificationRepository", companyVerificationRepository);
        ReflectionTestUtils.setField(jobSearchService, "canonicalCandidateJobMatchingService", canonicalCandidateJobMatchingService);
    }

    // =========================================================================
    // Category A: Salary Transparency
    // =========================================================================

    @Test
    @DisplayName("Salary: Formats complete disclosed compensation range with currency and pay period")
    void testDisclosedSalaryRangeFormatting() {
        JobPosting job = JobPosting.builder()
                .id(201L)
                .title("Staff Backend Engineer")
                .company("FinTech Corp")
                .location("Mumbai, India")
                .salaryMin(new BigDecimal("2000000"))
                .salaryMax(new BigDecimal("3500000"))
                .currency("INR")
                .payPeriod("ANNUAL")
                .isSalaryDisclosed(true)
                .isSalaryNegotiable(false)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(new JobSearchCriteria(), null);
        JobSearchResultDto dto = res.getContent().get(0);

        assertTrue(dto.getIsSalaryDisclosed());
        assertFalse(dto.getIsSalaryNegotiable());
        assertEquals("INR", dto.getCurrency());
        assertEquals(2000000, dto.getSalaryMin());
        assertEquals(3500000, dto.getSalaryMax());
        assertEquals("₹2,000,000 - ₹3,500,000 / yr", dto.getSalary());
    }

    @Test
    @DisplayName("Salary: Appends (Negotiable) when compensation is disclosed and negotiable")
    void testDisclosedNegotiableSalary() {
        JobPosting job = JobPosting.builder()
                .id(202L)
                .title("Product Designer")
                .company("Designify")
                .location("Bengaluru, India")
                .salaryMin(new BigDecimal("1200000"))
                .salaryMax(new BigDecimal("1800000"))
                .currency("INR")
                .payPeriod("ANNUAL")
                .isSalaryDisclosed(true)
                .isSalaryNegotiable(true)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(new JobSearchCriteria(), null);
        JobSearchResultDto dto = res.getContent().get(0);

        assertTrue(dto.getIsSalaryNegotiable());
        assertTrue(dto.getSalary().contains("(Negotiable)"));
        assertEquals("₹1,200,000 - ₹1,800,000 / yr (Negotiable)", dto.getSalary());
    }

    @Test
    @DisplayName("Salary: Displays 'Salary not disclosed' honestly when isSalaryDisclosed is false")
    void testUndisclosedSalaryDisplay() {
        JobPosting job = JobPosting.builder()
                .id(203L)
                .title("VP of Engineering")
                .company("Stealth Enterprise")
                .location("Delhi, India")
                .salaryMin(new BigDecimal("5000000"))
                .salaryMax(new BigDecimal("8000000"))
                .isSalaryDisclosed(false)
                .isSalaryNegotiable(false)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(new JobSearchCriteria(), null);
        JobSearchResultDto dto = res.getContent().get(0);

        assertFalse(dto.getIsSalaryDisclosed());
        assertNull(dto.getSalaryMin());
        assertNull(dto.getSalaryMax());
        assertEquals("Salary not disclosed", dto.getSalary());
    }

    @Test
    @DisplayName("Salary: Displays 'Salary negotiable' when undisclosed but explicitly negotiable")
    void testUndisclosedNegotiableSalaryDisplay() {
        JobPosting job = JobPosting.builder()
                .id(204L)
                .title("Principal Consultant")
                .company("Consult Co")
                .location("Hyderabad, India")
                .isSalaryDisclosed(false)
                .isSalaryNegotiable(true)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(new JobSearchCriteria(), null);
        JobSearchResultDto dto = res.getContent().get(0);

        assertFalse(dto.getIsSalaryDisclosed());
        assertTrue(dto.getIsSalaryNegotiable());
        assertEquals("Salary negotiable", dto.getSalary());
    }

    @Test
    @DisplayName("Salary: Formats international currencies like USD cleanly")
    void testInternationalCurrencySalary() {
        JobPosting job = JobPosting.builder()
                .id(205L)
                .title("Remote Site Reliability Engineer")
                .company("Global Cloud")
                .location("Remote")
                .salaryMin(new BigDecimal("120000"))
                .salaryMax(new BigDecimal("160000"))
                .currency("USD")
                .payPeriod("ANNUAL")
                .isSalaryDisclosed(true)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(new JobSearchCriteria(), null);
        JobSearchResultDto dto = res.getContent().get(0);

        assertEquals("USD", dto.getCurrency());
        assertEquals("$120,000 - $160,000 / yr", dto.getSalary());
    }

    // =========================================================================
    // Category B: Employment Conditions
    // =========================================================================

    @Test
    @DisplayName("Conditions: Maps employment type, work arrangement, and physical location accurately")
    void testEmploymentConditionsMapping() {
        JobPosting job = JobPosting.builder()
                .id(206L)
                .title("Full Stack Intern")
                .company("Tech Innovations")
                .location("Pune, Maharashtra, India")
                .employmentType("Internship")
                .workMode("Hybrid")
                .experienceLevel("Entry-level")
                .minExperienceYears(0)
                .maxExperienceYears(1)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(new JobSearchCriteria(), null);
        JobSearchResultDto dto = res.getContent().get(0);

        assertEquals("Internship", dto.getEmploymentType());
        assertEquals("Hybrid", dto.getWorkplaceType());
        assertEquals("Pune, Maharashtra, India", dto.getLocation());
        assertEquals("0-1 yrs", dto.getExperienceRangeFormatted());
    }

    // =========================================================================
    // Category C: Job Freshness & Timestamps
    // =========================================================================

    @Test
    @DisplayName("Freshness: Prioritizes publishedAt over older createdAt timestamp")
    void testPublishedAtPrioritizedOverCreatedAt() {
        LocalDateTime now = LocalDateTime.now();
        JobPosting job = JobPosting.builder()
                .id(207L)
                .createdAt(now.minusDays(45)) // Draft created 45 days ago
                .publishedAt(now.minusHours(3)) // Published 3 hours ago
                .status("ACTIVE")
                .build();

        JobSearchServiceImpl.JobFreshnessPresentation pres = jobSearchService.resolveFreshness(job, now);

        assertEquals("Posted 3 hours ago", pres.getLabel());
        assertEquals("RECENT", pres.getCategory());
        assertFalse(pres.isClosingSoon());
    }

    @Test
    @DisplayName("Freshness: Distinguishes updated jobs from newly published jobs")
    void testUpdatedJobFreshness() {
        LocalDateTime now = LocalDateTime.now();
        JobPosting job = JobPosting.builder()
                .id(208L)
                .createdAt(now.minusDays(30))
                .publishedAt(now.minusDays(30)) // Published 30 days ago
                .updatedAt(now.minusHours(4))   // Updated 4 hours ago
                .status("ACTIVE")
                .build();

        JobSearchServiceImpl.JobFreshnessPresentation pres = jobSearchService.resolveFreshness(job, now);

        assertEquals("Updated today", pres.getLabel());
        assertEquals("UPDATED", pres.getCategory());
        assertFalse(pres.isClosingSoon());
    }

    @Test
    @DisplayName("Freshness: Detects closing soon status when expiresAt is within 72 hours")
    void testClosingSoonFreshness() {
        LocalDateTime now = LocalDateTime.now();
        JobPosting job = JobPosting.builder()
                .id(209L)
                .publishedAt(now.minusDays(10))
                .expiresAt(now.plusHours(24)) // Expires in 24 hours
                .status("ACTIVE")
                .build();

        JobSearchServiceImpl.JobFreshnessPresentation pres = jobSearchService.resolveFreshness(job, now);

        assertTrue(pres.isClosingSoon());
        assertEquals("CLOSING_SOON", pres.getCategory());
        assertTrue(pres.getLabel().contains("Closing in"));
    }

    @Test
    @DisplayName("Freshness: Marks applications closed when job status is CLOSED")
    void testClosedJobFreshness() {
        LocalDateTime now = LocalDateTime.now();
        JobPosting job = JobPosting.builder()
                .id(210L)
                .publishedAt(now.minusDays(2))
                .status("CLOSED")
                .build();

        JobSearchServiceImpl.JobFreshnessPresentation pres = jobSearchService.resolveFreshness(job, now);

        assertEquals("Applications closed", pres.getLabel());
        assertEquals("CLOSED", pres.getCategory());
        assertFalse(pres.isClosingSoon());
    }

    // =========================================================================
    // Category D: Candidate-Job Match Indicators
    // =========================================================================

    @Test
    @DisplayName("Matching: Populates genuine match score and evidence when candidate is authenticated")
    void testAuthenticatedCandidateMatchIndicator() {
        Long candidateId = 999L;
        JobPosting job = JobPosting.builder()
                .id(211L)
                .title("Full Stack Lead")
                .company("Acme Global")
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        CanonicalMatchResultDto matchResult = CanonicalMatchResultDto.builder()
                .jobId(211L)
                .candidateId(candidateId)
                .matchScore(88.0)
                .scoreAvailable(true)
                .compatibilityTier("EXCELLENT_MATCH")
                .matchedRequiredSkills(List.of("Java", "Spring Boot", "PostgreSQL"))
                .missingRequiredSkills(List.of("Kubernetes"))
                .summaryExplanation("Strong profile alignment with core Java and Spring Boot requirements.")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));
        when(canonicalCandidateJobMatchingService.batchEvaluateJobMatches(eq(candidateId), anyList()))
                .thenReturn(Map.of(211L, matchResult));

        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(new JobSearchCriteria(), candidateId);
        JobSearchResultDto dto = res.getContent().get(0);

        assertNotNull(dto.getMatchScore());
        assertEquals(88.0, dto.getMatchScore());
        assertTrue(dto.getIsMatchScoreAvailable());
        assertEquals(3, dto.getMatchedSkills().size());
        assertTrue(dto.getMatchedSkills().contains("Java"));
        assertEquals(1, dto.getMissingSkills().size());
        assertTrue(dto.getMissingSkills().contains("Kubernetes"));
        assertTrue(dto.getBadges().stream().anyMatch(b -> "match-score".equals(b.getType()) && "88% Match".equals(b.getText())));
    }

    @Test
    @DisplayName("Matching: Never fabricates match score when candidate is unauthenticated or score is unavailable")
    void testUnauthenticatedCandidateNoMatchScoreFabrication() {
        JobPosting job = JobPosting.builder()
                .id(212L)
                .title("DevOps Engineer")
                .company("Cloud Works")
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        // Unauthenticated candidate (currentUserId = null)
        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(new JobSearchCriteria(), null);
        JobSearchResultDto dto = res.getContent().get(0);

        assertNull(dto.getMatchScore());
        assertFalse(dto.getIsMatchScoreAvailable());
        assertTrue(dto.getMatchedSkills().isEmpty());
        assertTrue(dto.getBadges().stream().noneMatch(b -> "match-score".equals(b.getType())));
    }
}

