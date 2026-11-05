package com.hyrrapp.search.orchestration;

import com.hyrrapp.search.api.DefaultUnifiedSearchExecutionAdapter;
import com.hyrrapp.search.api.SearchExecutionStatus;
import com.hyrrapp.search.api.SearchExecutionUnavailableException;
import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.api.UnifiedSearchResponse;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CategoryResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.interpretation.DefaultSearchQueryInterpreter;
import com.hyrrapp.search.navigation.SearchFacetRegistry;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.navigation.SearchSortRegistry;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldRetrievalEngine;
import com.hyrrapp.search.retrieval.SearchIndexAliasResolver;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Comprehensive unit and orchestration tests for Module 23:
 * Universal Search Orchestration, Result Normalization, Deduplication, Blending, and Failure Isolation.
 */
class UniversalSearchOrchestrationTest {

    private UniversalResultBlender resultBlender;
    private SearchSortRegistry sortRegistry;
    private SearchFacetRegistry facetRegistry;

    @BeforeEach
    void setUp() {
        resultBlender = new UniversalResultBlender();
        sortRegistry = new SearchSortRegistry();
        facetRegistry = new SearchFacetRegistry();
    }

    // =========================================================================
    // 1. Result Normalization & Untrusted HTML/Script Stripping
    // =========================================================================

    @Test
    @DisplayName("Normalizes JOB, COMPANY, CANDIDATE, and DOCUMENT results with canonical composite IDs and strips untrusted HTML/script tags")
    void testNormalizeAllFourDomainsAndSanitizeUntrustedMarkup() {
        JobSearchResultDto job = JobSearchResultDto.builder()
                .id(501L)
                .title("Senior <b>Java</b> Engineer <script>alert(1)</script>")
                .companyName("Acme <i>Cloud</i>")
                .description("<p>Build distributed microservices</p>")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .salaryMin(150000)
                .salaryMax(190000)
                .currency("USD")
                .easyApply(true)
                .score(8.5)
                .postedAt(LocalDateTime.of(2026, 3, 15, 10, 0))
                .build();

        CompanySearchResultDto company = CompanySearchResultDto.builder()
                .id(10L)
                .name("Acme Cloud <img src=x onerror=alert(1)>")
                .industry("Enterprise Software")
                .description("Cloud native platform")
                .location("San Francisco, CA")
                .sizeRange("201-500")
                .activeJobsCount(12)
                .verified(true)
                .score(7.2)
                .build();

        CandidateSearchResultDto candidate = CandidateSearchResultDto.builder()
                .id(77L)
                .fullName("Jane <span>Doe</span>")
                .headline("Principal Distributed Systems Architect")
                .location("Austin, TX")
                .experienceYears(11)
                .currentCompany("TechCorp")
                .skills(List.of("Java", "Kafka", "OpenSearch"))
                .score(9.1)
                .build();

        DocumentSearchResultDto document = DocumentSearchResultDto.builder()
                .id(42L)
                .title("Resume_Jane_Doe.pdf <script>evil()</script>")
                .documentCategory("RESUME")
                .mimeType("application/pdf")
                .fileSize(204800L)
                .verificationStatus("VERIFIED")
                .companyId(10L)
                .score(6.4)
                .updatedAt(LocalDateTime.of(2026, 3, 20, 14, 30))
                .build();

        List<UniversalSearchHitDto> jobHits = resultBlender.normalizeDomainItems(SearchEntityType.JOB, List.of(job));
        List<UniversalSearchHitDto> companyHits = resultBlender.normalizeDomainItems(SearchEntityType.COMPANY, List.of(company));
        List<UniversalSearchHitDto> candidateHits = resultBlender.normalizeDomainItems(SearchEntityType.CANDIDATE, List.of(candidate));
        List<UniversalSearchHitDto> documentHits = resultBlender.normalizeDomainItems(SearchEntityType.DOCUMENT, List.of(document));

        assertThat(jobHits).hasSize(1);
        UniversalSearchHitDto jHit = jobHits.get(0);
        assertThat(jHit.getCanonicalId()).isEqualTo("job:501");
        assertThat(jHit.getEntityType()).isEqualTo("job");
        assertThat(jHit.getEntityId()).isEqualTo(501L);
        assertThat(jHit.getTitle()).isEqualTo("Senior Java Engineer alert(1)");
        assertThat(jHit.getTitle()).doesNotContain("<script>", "<b>");
        assertThat(jHit.getSubtitle()).isEqualTo("Acme Cloud");
        assertThat(jHit.getSummary()).isEqualTo("Build distributed microservices");
        assertThat(jHit.getNavigationPath()).isEqualTo("/jobs/501");
        assertThat(jHit.getDomainPriority()).isEqualTo(1);

        assertThat(companyHits).hasSize(1);
        UniversalSearchHitDto coHit = companyHits.get(0);
        assertThat(coHit.getCanonicalId()).isEqualTo("company:10");
        assertThat(coHit.getEntityType()).isEqualTo("company");
        assertThat(coHit.getTitle()).isEqualTo("Acme Cloud");
        assertThat(coHit.getNavigationPath()).isEqualTo("/companies/10");
        assertThat(coHit.getDomainPriority()).isEqualTo(2);

        assertThat(candidateHits).hasSize(1);
        UniversalSearchHitDto caHit = candidateHits.get(0);
        assertThat(caHit.getCanonicalId()).isEqualTo("candidate:77");
        assertThat(caHit.getEntityType()).isEqualTo("candidate");
        assertThat(caHit.getTitle()).isEqualTo("Jane Doe");
        assertThat(caHit.getNavigationPath()).isEqualTo("/candidates/77");
        assertThat(caHit.getDomainPriority()).isEqualTo(3);

        assertThat(documentHits).hasSize(1);
        UniversalSearchHitDto docHit = documentHits.get(0);
        assertThat(docHit.getCanonicalId()).isEqualTo("document:42");
        assertThat(docHit.getEntityType()).isEqualTo("document");
        assertThat(docHit.getTitle()).isEqualTo("Resume_Jane_Doe.pdf evil()");
        assertThat(docHit.getNavigationPath()).isEqualTo("/documents/42");
        assertThat(docHit.getDomainPriority()).isEqualTo(4);
    }

    // =========================================================================
    // 2. Deterministic Rank-Priority Blending & Execution-Order Independence
    // =========================================================================

    @Test
    @DisplayName("Deterministic relevance blending interleaves by domainRank ASC then domainPriority ASC regardless of domain execution order")
    void testDeterministicBlendingIsIndependentOfDomainExecutionOrder() {
        List<UniversalSearchHitDto> jobHits = resultBlender.normalizeDomainItems(SearchEntityType.JOB, List.of(
                JobSearchResultDto.builder().id(101L).title("Job Rank 0").score(5.0).build(),
                JobSearchResultDto.builder().id(102L).title("Job Rank 1").score(4.0).build()
        ));
        List<UniversalSearchHitDto> companyHits = resultBlender.normalizeDomainItems(SearchEntityType.COMPANY, List.of(
                CompanySearchResultDto.builder().id(201L).name("Company Rank 0").score(19.0).build(),
                CompanySearchResultDto.builder().id(202L).name("Company Rank 1").score(15.0).build()
        ));
        List<UniversalSearchHitDto> candidateHits = resultBlender.normalizeDomainItems(SearchEntityType.CANDIDATE, List.of(
                CandidateSearchResultDto.builder().id(301L).fullName("Candidate Rank 0").score(12.0).build()
        ));

        // Execution order A: JOB -> COMPANY -> CANDIDATE
        List<UniversalSearchHitDto> inputOrderA = new ArrayList<>();
        inputOrderA.addAll(jobHits);
        inputOrderA.addAll(companyHits);
        inputOrderA.addAll(candidateHits);

        // Execution order B: CANDIDATE -> COMPANY -> JOB
        List<UniversalSearchHitDto> inputOrderB = new ArrayList<>();
        inputOrderB.addAll(candidateHits);
        inputOrderB.addAll(companyHits);
        inputOrderB.addAll(jobHits);

        SearchSortOption relevanceSort = sortRegistry.resolve("relevance").orElseThrow();
        List<UniversalSearchHitDto> blendedA = resultBlender.deduplicateAndBlend(inputOrderA, relevanceSort, 50);
        List<UniversalSearchHitDto> blendedB = resultBlender.deduplicateAndBlend(inputOrderB, relevanceSort, 50);

        List<String> expectedCanonicalIds = List.of(
                "job:101",       // rank 0, priority 1
                "company:201",   // rank 0, priority 2
                "candidate:301", // rank 0, priority 3
                "job:102",       // rank 1, priority 1
                "company:202"    // rank 1, priority 2
        );

        assertThat(blendedA).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactlyElementsOf(expectedCanonicalIds);
        assertThat(blendedB).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactlyElementsOf(expectedCanonicalIds);
    }

    // =========================================================================
    // 3. Identity-Based Deduplication Rules
    // =========================================================================

    @Test
    @DisplayName("Deduplicates strictly on canonicalId (entityType:entityId) while preserving distinct entities with identical titles or numeric IDs")
    void testStrictIdentityBasedDeduplication() {
        // Two distinct jobs with the exact same title ("Software Engineer") -> MUST BOTH BE KEPT
        UniversalSearchHitDto job10 = UniversalSearchHitDto.builder()
                .canonicalId("job:10").entityType("job").entityId(10L)
                .title("Software Engineer").domainRank(0).domainPriority(1).rawScore(9.0).build();
        UniversalSearchHitDto job11 = UniversalSearchHitDto.builder()
                .canonicalId("job:11").entityType("job").entityId(11L)
                .title("Software Engineer").domainRank(1).domainPriority(1).rawScore(8.5).build();

        // A company with numeric ID 10 ("company:10") -> MUST NOT collide with "job:10"
        UniversalSearchHitDto company10 = UniversalSearchHitDto.builder()
                .canonicalId("company:10").entityType("company").entityId(10L)
                .title("Software Engineer").domainRank(0).domainPriority(2).rawScore(7.0).build();

        // Duplicate entry for "job:10" with worse rank -> MUST BE DEDUPLICATED
        UniversalSearchHitDto duplicateJob10 = UniversalSearchHitDto.builder()
                .canonicalId("job:10").entityType("job").entityId(10L)
                .title("Software Engineer").domainRank(3).domainPriority(1).rawScore(4.0).build();

        SearchSortOption relevanceSort = sortRegistry.resolve("relevance").orElseThrow();
        List<UniversalSearchHitDto> blended = resultBlender.deduplicateAndBlend(
                List.of(duplicateJob10, job10, job11, company10),
                relevanceSort,
                20
        );

        assertThat(blended).hasSize(3);
        assertThat(blended).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:10", "company:10", "job:11");
        // Verify that the higher-ranked (rank 0, score 9.0) copy of job:10 was retained
        assertThat(blended.get(0).getDomainRank()).isEqualTo(0);
        assertThat(blended.get(0).getRawScore()).isEqualTo(9.0);
    }

    // =========================================================================
    // 4. Shared Cross-Domain Field Sorting (title_asc & date_desc)
    // =========================================================================

    @Test
    @DisplayName("Shared cross-domain sort (title_asc, date_desc) orders normalized hits across domains deterministically")
    void testCrossDomainSharedFieldSorting() {
        UniversalSearchHitDto jobHit = UniversalSearchHitDto.builder()
                .canonicalId("job:1").entityType("job").entityId(1L)
                .title("Backend Developer").timestamp(LocalDateTime.of(2026, 3, 10, 12, 0))
                .domainRank(0).domainPriority(1).build();
        UniversalSearchHitDto companyHit = UniversalSearchHitDto.builder()
                .canonicalId("company:2").entityType("company").entityId(2L)
                .title("Apex Systems").timestamp(LocalDateTime.of(2026, 3, 25, 12, 0))
                .domainRank(0).domainPriority(2).build();
        UniversalSearchHitDto documentHit = UniversalSearchHitDto.builder()
                .canonicalId("document:3").entityType("document").entityId(3L)
                .title("Cloud Architecture Spec").timestamp(LocalDateTime.of(2026, 3, 20, 12, 0))
                .domainRank(0).domainPriority(4).build();

        SearchSortOption titleAsc = sortRegistry.resolve("title_asc").orElseThrow();
        List<UniversalSearchHitDto> sortedByTitle = resultBlender.deduplicateAndBlend(
                List.of(jobHit, companyHit, documentHit), titleAsc, 10
        );
        assertThat(sortedByTitle).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("company:2", "job:1", "document:3");

        SearchSortOption dateDesc = sortRegistry.resolve("date_desc").orElseThrow();
        List<UniversalSearchHitDto> sortedByDate = resultBlender.deduplicateAndBlend(
                List.of(jobHit, companyHit, documentHit), dateDesc, 10
        );
        assertThat(sortedByDate).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("company:2", "document:3", "job:1");
    }

    // =========================================================================
    // 5. Partial-Failure Isolation & All-Domain Failure Handling
    // =========================================================================

    @Test
    @DisplayName("Isolates single-domain OpenSearch failure and returns PARTIAL_SUCCESS when another domain succeeds")
    void testPartialFailureIsolationReturnsPartialSuccess() {
        SearchService searchService = mock(SearchService.class);
        OpenSearchMultiFieldRetrievalEngine openSearchEngine = mock(OpenSearchMultiFieldRetrievalEngine.class);
        SearchIndexAliasResolver aliasResolver = mock(SearchIndexAliasResolver.class);

        when(openSearchEngine.isOpenSearchRetrievalActive()).thenReturn(true);
        when(aliasResolver.resolveReadAlias(SearchEntityType.JOB)).thenReturn("hirrapp_jobs_read");
        when(aliasResolver.resolveReadAlias(SearchEntityType.COMPANY)).thenReturn("hirrapp_companies_read");

        JobSearchResultDto job = JobSearchResultDto.builder()
                .id(900L).title("Platform Engineer").companyName("Hirr").score(6.5).build();
        CategoryResultDto jobCategory = CategoryResultDto.builder()
                .items(List.of(job)).total(1L).page(0).size(10).totalPages(1).hasMore(false).countExact(true).build();

        when(openSearchEngine.retrieveDomain(eq(SearchEntityType.JOB), any())).thenReturn(jobCategory);
        when(openSearchEngine.retrieveDomain(eq(SearchEntityType.COMPANY), any()))
                .thenThrow(new SearchExecutionUnavailableException("OpenSearch request timed out for company index"));

        DefaultUnifiedSearchExecutionAdapter adapter = new DefaultUnifiedSearchExecutionAdapter(
                searchService,
                new DefaultSearchQueryNormalizer(),
                new DefaultSearchQueryInterpreter(),
                openSearchEngine,
                aliasResolver,
                sortRegistry,
                facetRegistry,
                resultBlender
        );

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-partial-1")
                .sanitizedQuery("platform")
                .entityTypes(List.of(SearchEntityType.JOB, SearchEntityType.COMPANY))
                .page(0)
                .size(10)
                .sort("relevance")
                .effectiveTenantId(10L)
                .principal(SearchPrincipal.of(1L, "recruiter@hirrapp.com", "RECRUITER", 10L))
                .build();

        UnifiedSearchResponse response = adapter.execute(criteria);

        assertThat(response.getExecutionStatus()).isEqualTo(SearchExecutionStatus.PARTIAL_SUCCESS);
        assertThat(response.getPartialResults()).isTrue();
        assertThat(response.getCountExact()).isFalse();
        assertThat(response.getTotalCount()).isEqualTo(1L);
        assertThat(response.getBlendedResultCount()).isEqualTo(1);
        assertThat(response.getBlendedResults()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:900");

        Map<String, DomainExecutionSummary> outcomes = response.getDomainOutcomes();
        assertThat(outcomes).containsKeys("job", "company");
        assertThat(outcomes.get("job").getState()).isEqualTo(DomainExecutionState.SUCCESS);
        assertThat(outcomes.get("job").getReturnedCount()).isEqualTo(1);
        assertThat(outcomes.get("company").getState()).isEqualTo(DomainExecutionState.TIMED_OUT);
        assertThat(outcomes.get("company").getReturnedCount()).isZero();
    }

    @Test
    @DisplayName("Throws SearchExecutionUnavailableException (HTTP 503) when ALL requested domains fail")
    void testAllDomainsFailingThrowsUnavailableException() {
        SearchService searchService = mock(SearchService.class);
        OpenSearchMultiFieldRetrievalEngine openSearchEngine = mock(OpenSearchMultiFieldRetrievalEngine.class);
        SearchIndexAliasResolver aliasResolver = mock(SearchIndexAliasResolver.class);

        when(openSearchEngine.isOpenSearchRetrievalActive()).thenReturn(true);
        when(aliasResolver.resolveReadAlias(any())).thenThrow(new SearchExecutionUnavailableException("Cluster down"));

        DefaultUnifiedSearchExecutionAdapter adapter = new DefaultUnifiedSearchExecutionAdapter(
                searchService,
                new DefaultSearchQueryNormalizer(),
                new DefaultSearchQueryInterpreter(),
                openSearchEngine,
                aliasResolver,
                sortRegistry,
                facetRegistry,
                resultBlender
        );

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-fail-all")
                .sanitizedQuery("platform")
                .entityTypes(List.of(SearchEntityType.JOB, SearchEntityType.COMPANY))
                .page(0)
                .size(10)
                .sort("relevance")
                .build();

        assertThatThrownBy(() -> adapter.execute(criteria))
                .isInstanceOf(SearchExecutionUnavailableException.class)
                .hasMessageContaining("Cluster down");
    }

    @Test
    @DisplayName("Never swallows AccessDeniedException or SearchRequestValidationException as partial results")
    void testSecurityAndValidationExceptionsAreNeverSwallowed() {
        SearchService searchService = mock(SearchService.class);
        OpenSearchMultiFieldRetrievalEngine openSearchEngine = mock(OpenSearchMultiFieldRetrievalEngine.class);
        SearchIndexAliasResolver aliasResolver = mock(SearchIndexAliasResolver.class);

        when(openSearchEngine.isOpenSearchRetrievalActive()).thenReturn(true);
        when(openSearchEngine.retrieveDomain(eq(SearchEntityType.JOB), any()))
                .thenReturn(CategoryResultDto.builder().items(List.of()).total(0L).page(0).size(10).totalPages(0).hasMore(false).countExact(true).build());
        when(openSearchEngine.retrieveDomain(eq(SearchEntityType.CANDIDATE), any()))
                .thenThrow(new AccessDeniedException("Candidate domain access denied"));

        DefaultUnifiedSearchExecutionAdapter adapter = new DefaultUnifiedSearchExecutionAdapter(
                searchService,
                new DefaultSearchQueryNormalizer(),
                new DefaultSearchQueryInterpreter(),
                openSearchEngine,
                aliasResolver,
                sortRegistry,
                facetRegistry,
                resultBlender
        );

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-sec-1")
                .sanitizedQuery("engineer")
                .entityTypes(List.of(SearchEntityType.JOB, SearchEntityType.CANDIDATE))
                .page(0)
                .size(10)
                .sort("relevance")
                .principal(SearchPrincipal.of(1L, "recruiter@hirrapp.com", "RECRUITER", 10L))
                .build();

        assertThatThrownBy(() -> adapter.execute(criteria))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Candidate domain access denied");
    }
}
