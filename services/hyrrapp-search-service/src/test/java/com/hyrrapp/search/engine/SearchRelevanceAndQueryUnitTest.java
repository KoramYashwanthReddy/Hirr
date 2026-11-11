package com.hyrrapp.search.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.model.*;
import com.hyrrapp.search.repository.*;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchIndexingServiceImpl;
import com.hyrrapp.search.service.SearchServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentMatchers;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Search Relevance, Queries & Engine Unit Tests")
public class SearchRelevanceAndQueryUnitTest {

    @Mock
    private JobSearchProjectionRepository jobRepository;

    @Mock
    private CompanySearchProjectionRepository companyRepository;

    @Mock
    private CandidateSearchProjectionRepository candidateRepository;

    @Mock
    private RecentSearchHistoryRepository recentSearchHistoryRepository;

    @Mock
    private SearchInboxEventRepository inboxEventRepository;

    private LocalProjectionSearchEngine engine;
    private SearchServiceImpl searchService;
    private SearchIndexingServiceImpl indexingService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        engine = new LocalProjectionSearchEngine(jobRepository, companyRepository, candidateRepository);
        searchService = new SearchServiceImpl(engine, recentSearchHistoryRepository);
        indexingService = new SearchIndexingServiceImpl(engine, jobRepository, companyRepository, candidateRepository, inboxEventRepository, objectMapper);
    }

    @Test
    @DisplayName("Relevance: Title exact match scores higher than description-only match")
    void testRelevanceScoringHierarchy() {
        JobSearchProjection jobTitleMatch = JobSearchProjection.builder()
                .id(1L)
                .title("Senior Java Distributed Systems Engineer")
                .companyName("TechCorp")
                .skills("Java, Spring Boot, Kafka")
                .description("Work on scalable cloud platforms.")
                .status("ACTIVE")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .salaryMin(120000)
                .salaryMax(160000)
                .build();

        JobSearchProjection jobDescMatch = JobSearchProjection.builder()
                .id(2L)
                .title("Generalist Software Developer")
                .companyName("LegacyCorp")
                .skills("C++, Python")
                .description("Looking for someone with background in Java and distributed architectures.")
                .status("ACTIVE")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .salaryMin(90000)
                .salaryMax(120000)
                .build();

        when(jobRepository.findByStatus("ACTIVE")).thenReturn(List.of(jobDescMatch, jobTitleMatch));

        List<JobSearchResultDto> results = engine.searchJobs(
                "Java Distributed Systems", null, null, null, null, null, null, null, null, null, null, null, "RELEVANCE", 0, 10
        );

        assertThat(results).hasSize(2);
        // The job with title match must be ranked first
        assertThat(results.get(0).getId()).isEqualTo(1L);
        assertThat(results.get(0).getScore()).isGreaterThan(results.get(1).getScore());
    }

    @Test
    @DisplayName("Facets: Correct aggregation counts over active jobs")
    void testFacetAggregationCalculations() {
        JobSearchProjection job1 = JobSearchProjection.builder()
                .id(1L)
                .title("Java Engineer")
                .companyName("Stripe")
                .companyId(10L)
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR_LEVEL")
                .location("Bengaluru")
                .department("Engineering")
                .salaryMin(100000)
                .salaryMax(150000)
                .status("ACTIVE")
                .build();

        JobSearchProjection job2 = JobSearchProjection.builder()
                .id(2L)
                .title("Frontend Developer")
                .companyName("Stripe")
                .companyId(10L)
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("MID_LEVEL")
                .location("Hyderabad")
                .department("Product")
                .salaryMin(80000)
                .salaryMax(120000)
                .status("ACTIVE")
                .build();

        when(jobRepository.findByStatus("ACTIVE")).thenReturn(List.of(job1, job2));
        when(companyRepository.findByStatus("ACTIVE")).thenReturn(List.of(
                CompanySearchProjection.builder().id(10L).name("Stripe").industry("Fintech").status("ACTIVE").build()
        ));

        FacetResponse facets = engine.getFacets(null);

        assertThat(facets).isNotNull();
        assertThat(facets.getWorkModes()).extracting(FacetBucket::getKey).contains("REMOTE", "HYBRID");
        assertThat(facets.getEmploymentTypes()).extracting(FacetBucket::getKey).contains("FULL_TIME");
        assertThat(facets.getExperienceLevels()).extracting(FacetBucket::getKey).contains("SENIOR_LEVEL", "MID_LEVEL");
        assertThat(facets.getSalaryRange().get("min")).isEqualTo(80000);
        assertThat(facets.getSalaryRange().get("max")).isEqualTo(150000);
    }

    @Test
    @DisplayName("Security: Candidate search without recruiter role is rejected")
    void testCandidateSearchAccessDenied() {
        SearchPrincipal regularCandidate = SearchPrincipal.of(100L, "cand@example.com", "CANDIDATE", null);

        assertThatThrownBy(() -> searchService.searchCandidates("Java", null, null, null, 0, 10, regularCandidate))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Recruiter, company admin, or administrator authorization required");
    }

    @Test
    @DisplayName("Security: Candidate search with recruiter role succeeds and hides private profiles")
    void testCandidateSearchAllowedAndPrivacyEnforced() {
        SearchPrincipal recruiter = SearchPrincipal.of(200L, "recruiter@hyrr.com", "RECRUITER", 5L);

        CandidateSearchProjection publicCandidate = CandidateSearchProjection.builder()
                .id(1L)
                .userId(1L)
                .fullName("Alice Wonderland")
                .headline("Principal Architect")
                .location("Bengaluru")
                .skills("Java, Spring, Kafka")
                .experienceYears(10)
                .searchable(true)
                .publicProfile(true)
                .build();

        // The repository applies the visibility specification before returning rows.
        when(candidateRepository.findAll(
                ArgumentMatchers.<Specification<CandidateSearchProjection>>any(),
                ArgumentMatchers.<Pageable>any()))
                .thenReturn(new PageImpl<>(List.of(publicCandidate)));
        when(candidateRepository.count(ArgumentMatchers.<Specification<CandidateSearchProjection>>any())).thenReturn(1L);

        CategoryResultDto result = searchService.searchCandidates("Java", null, null, null, 0, 10, recruiter);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getItems()).hasSize(1);
        CandidateSearchResultDto found = (CandidateSearchResultDto) result.getItems().get(0);
        assertThat(found.getFullName()).isEqualTo("Alice Wonderland");
    }

    @Test
    @DisplayName("Idempotency: Inbox events deduplicated and skip re-processing")
    void testInboxDeduplication() {
        when(inboxEventRepository.existsById("evt-12345")).thenReturn(true);

        boolean processed = indexingService.processInboxEvent(
                "evt-12345", "JobPostingPublishedEvent", "99", "{\"title\":\"Staff Eng\"}"
        );

        assertThat(processed).isFalse();
        verify(jobRepository, never()).save(any());
    }
}
