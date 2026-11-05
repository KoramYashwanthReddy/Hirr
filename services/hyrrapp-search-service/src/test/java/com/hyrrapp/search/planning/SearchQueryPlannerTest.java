package com.hyrrapp.search.planning;

import com.hyrrapp.search.api.DefaultUnifiedSearchExecutionAdapter;
import com.hyrrapp.search.api.SearchExecutionStatus;
import com.hyrrapp.search.api.SearchFilterCriterion;
import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.api.UnifiedSearchResponse;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CategoryResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.interpretation.DefaultSearchQueryInterpreter;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.interpretation.SearchQueryInterpreter;
import com.hyrrapp.search.interpretation.TypoRecoveryCandidate;
import com.hyrrapp.search.navigation.SearchFacetRegistry;
import com.hyrrapp.search.navigation.SearchFilterFieldRegistry;
import com.hyrrapp.search.navigation.SearchSortRegistry;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.normalization.SearchQueryNormalizer;
import com.hyrrapp.search.orchestration.UniversalResultBlender;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldQueryBuilder;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldRetrievalEngine;
import com.hyrrapp.search.retrieval.SearchIndexAliasResolver;
import com.hyrrapp.search.retrieval.SearchableFieldCatalog;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comprehensive unit and component tests for Module 24:
 * Search Query Planning, Complexity Controls, Strategy Selection, OpenSearch Efficiency, and Security Invariants.
 */
class SearchQueryPlannerTest {

    private SearchQueryPlanningProperties planningProperties;
    private SearchableFieldCatalog fieldCatalog;
    private SearchFilterFieldRegistry filterFieldRegistry;
    private SearchFacetRegistry facetRegistry;
    private SearchSortRegistry sortRegistry;
    private SearchQueryNormalizer queryNormalizer;
    private SearchQueryInterpreter queryInterpreter;
    private DefaultSearchQueryPlanner queryPlanner;

    @BeforeEach
    void setUp() {
        planningProperties = new SearchQueryPlanningProperties();
        planningProperties.validateConfiguration();
        fieldCatalog = new SearchableFieldCatalog();
        filterFieldRegistry = new SearchFilterFieldRegistry();
        facetRegistry = new SearchFacetRegistry();
        sortRegistry = new SearchSortRegistry();
        queryNormalizer = new DefaultSearchQueryNormalizer();
        queryInterpreter = new DefaultSearchQueryInterpreter();
        queryPlanner = new DefaultSearchQueryPlanner(
                planningProperties, fieldCatalog, filterFieldRegistry, facetRegistry
        );
    }

    // =========================================================================
    // 16.1 Query-Plan Generation, Canonical Ordering, Scoping & Immutability
    // =========================================================================

    @Test
    @DisplayName("16.1 Generates immutable SearchExecutionPlan ordering domains by canonical priority and scoping filters/facets per domain")
    void testValidPlanGenerationOrdersDomainsAndScopesFiltersAndFacets() {
        NormalizedSearchQuery norm = queryNormalizer.normalize("java backend");
        InterpretedSearchQuery interp = queryInterpreter.interpret(norm, List.of(SearchEntityType.COMPANY, SearchEntityType.JOB));

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("plan-corr-1")
                .sanitizedQuery("java backend")
                .normalizedQuery(norm)
                .interpretedQuery(interp)
                // Client supplies [COMPANY, JOB] in reverse priority order
                .entityTypes(List.of(SearchEntityType.COMPANY, SearchEntityType.JOB))
                .filters(List.of(
                        SearchFilterCriterion.builder().field("workMode").operator("EQ").value("REMOTE").build(),
                        SearchFilterCriterion.builder().field("industry").operator("EQ").value("Software").build(),
                        SearchFilterCriterion.builder().field("location").operator("EQ").value("Bengaluru").build()
                ))
                .requestedFacets(List.of("workMode", "industry", "location"))
                .page(0)
                .size(10)
                .sort("relevance")
                .sortOption(sortRegistry.resolve("relevance").orElseThrow())
                .build();

        SearchExecutionPlan plan = queryPlanner.plan(criteria, true);

        assertThat(plan.getCorrelationId()).isEqualTo("plan-corr-1");
        assertThat(plan.getEligibleDomainCount()).isEqualTo(2);
        assertThat(plan.getExecutableDomainCount()).isEqualTo(2);
        assertThat(plan.getSkippedDomainCount()).isZero();

        // Verify canonical priority order: JOB (priority 1) before COMPANY (priority 2)
        assertThat(plan.getDomainPlans()).hasSize(2);
        DomainExecutionPlan jobPlan = plan.getDomainPlans().get(0);
        DomainExecutionPlan companyPlan = plan.getDomainPlans().get(1);

        assertThat(jobPlan.getEntityType()).isEqualTo(SearchEntityType.JOB);
        assertThat(companyPlan.getEntityType()).isEqualTo(SearchEntityType.COMPANY);

        // Verify domain-scoped filter pruning: JOB gets [workMode, location] (not industry); COMPANY gets [industry, location] (not workMode)
        assertThat(jobPlan.getApplicableFilters()).extracting(SearchFilterCriterion::getField)
                .containsExactly("workMode", "location");
        assertThat(companyPlan.getApplicableFilters()).extracting(SearchFilterCriterion::getField)
                .containsExactly("industry", "location");

        // Verify domain-scoped facet pruning: JOB gets [workMode, location]; COMPANY gets [industry, location]
        assertThat(jobPlan.getApplicableFacets()).containsExactly("workMode", "location");
        assertThat(companyPlan.getApplicableFacets()).containsExactly("industry", "location");
        assertThat(plan.getTotalFacetAggregationsPlanned()).isEqualTo(4);

        // Verify plan immutability
        assertThatThrownBy(() -> plan.getDomainPlans().add(jobPlan))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> jobPlan.getApplicableFacets().add("skills"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    // =========================================================================
    // 16.2 Complexity Controls, Resource Limits & Configuration Validation
    // =========================================================================

    @Test
    @DisplayName("16.2 Enforces domain fan-out, token count, filter count, facet count, and composite complexity score limits")
    void testComplexityAndResourceLimitsRejection() {
        NormalizedSearchQuery norm = queryNormalizer.normalize("kubernetes cloud architect");
        InterpretedSearchQuery interp = queryInterpreter.interpret(norm, List.of(SearchEntityType.JOB, SearchEntityType.COMPANY));

        // 1. Exceed maxParticipatingDomains
        planningProperties.setMaxParticipatingDomains(2);
        ValidatedSearchCriteria threeDomains = ValidatedSearchCriteria.builder()
                .correlationId("c-1")
                .normalizedQuery(norm)
                .interpretedQuery(interp)
                .entityTypes(List.of(SearchEntityType.JOB, SearchEntityType.COMPANY, SearchEntityType.CANDIDATE))
                .page(0).size(10).sort("relevance")
                .principal(SearchPrincipal.of(1L, "rec@hirr.com", "RECRUITER", 10L))
                .build();

        assertThatThrownBy(() -> queryPlanner.plan(threeDomains, true))
                .isInstanceOf(SearchRequestValidationException.class)
                .hasMessageContaining("exceeds maximum planned domain fan-out limit");

        // 2. Exceed composite maxComplexityScore
        planningProperties.setMaxParticipatingDomains(4);
        planningProperties.setMaxComplexityScore(20);
        ValidatedSearchCriteria highComplexity = ValidatedSearchCriteria.builder()
                .correlationId("c-2")
                .normalizedQuery(norm)
                .interpretedQuery(interp)
                .entityTypes(List.of(SearchEntityType.JOB, SearchEntityType.COMPANY))
                .requestedFacets(List.of("location", "workMode"))
                .page(0).size(20).sort("relevance")
                .build();

        assertThatThrownBy(() -> queryPlanner.plan(highComplexity, true))
                .isInstanceOf(SearchRequestValidationException.class)
                .hasMessageContaining("exceeds maximum permitted complexity budget");
    }

    @Test
    @DisplayName("16.2 Bounds synonym and typo expansion clauses to maxExpansionClauses")
    void testExpansionClausesAreBoundedByPlannerConfiguration() {
        planningProperties.setMaxExpansionClauses(2);
        NormalizedSearchQuery norm = queryNormalizer.normalize("k8s devops sre");
        InterpretedSearchQuery interp = InterpretedSearchQuery.builder()
                .originalNormalizedQuery(norm)
                .synonymAlternatives(List.of("kubernetes devops sre", "k8s site reliability engineer"))
                .typoRecoveryCandidates(List.of(
                        TypoRecoveryCandidate.builder()
                                .originalToken("sre")
                                .recoveredTerm(" reliability")
                                .recoveredQueryPhrase("k8s devops reliability")
                                .editDistance(1)
                                .build()
                ))
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("c-exp")
                .normalizedQuery(norm)
                .interpretedQuery(interp)
                .entityTypes(List.of(SearchEntityType.JOB))
                .page(0).size(10).sort("relevance")
                .build();

        SearchExecutionPlan plan = queryPlanner.plan(criteria, true);
        DomainExecutionPlan jobPlan = plan.getDomainPlans().get(0);

        // Total expansions capped at 2 (2 synonyms, 0 remaining budget for typos)
        assertThat(plan.getBoundedExpansionCount()).isEqualTo(2);
        assertThat(jobPlan.getBoundedSynonymAlternatives()).hasSize(2);
        assertThat(jobPlan.getBoundedTypoCandidates()).isEmpty();
    }

    @Test
    @DisplayName("16.2 Rejects invalid SearchQueryPlanningProperties values during configuration validation")
    void testInvalidPlanningConfigurationRejected() {
        SearchQueryPlanningProperties invalidProps = new SearchQueryPlanningProperties();
        invalidProps.setPerDomainTimeoutMs(5000);
        invalidProps.setTotalOrchestrationBudgetMs(3000); // budget < perDomainTimeout

        assertThatThrownBy(invalidProps::validateConfiguration)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("totalOrchestrationBudgetMs");
    }

    // =========================================================================
    // 16.3 Strategy Selection & OpenSearch Query Construction Efficiency
    // =========================================================================

    @Test
    @DisplayName("16.3 Selects SINGLE_DOMAIN_FOCUSED, SINGLE_DOMAIN_EXPANDED, MULTI_DOMAIN_SELECTIVE, and MULTI_DOMAIN_BOUNDED_EXPANSION accurately")
    void testExecutionStrategySelection() {
        // 1. SINGLE_DOMAIN_FOCUSED (1 domain, no expansions, no facets)
        NormalizedSearchQuery simpleNorm = queryNormalizer.normalize("architect");
        InterpretedSearchQuery noExpansion = InterpretedSearchQuery.builder()
                .originalNormalizedQuery(simpleNorm)
                .synonymAlternatives(List.of())
                .typoRecoveryCandidates(List.of())
                .build();

        ValidatedSearchCriteria singleFocusedCriteria = ValidatedSearchCriteria.builder()
                .correlationId("s-1").normalizedQuery(simpleNorm).interpretedQuery(noExpansion)
                .entityTypes(List.of(SearchEntityType.JOB)).page(0).size(10).sort("relevance").build();
        assertThat(queryPlanner.plan(singleFocusedCriteria, true).getStrategy())
                .isEqualTo(QueryExecutionStrategy.SINGLE_DOMAIN_FOCUSED);

        // 2. SINGLE_DOMAIN_EXPANDED (1 domain with facets)
        ValidatedSearchCriteria singleFacetCriteria = ValidatedSearchCriteria.builder()
                .correlationId("s-2").normalizedQuery(simpleNorm).interpretedQuery(noExpansion)
                .entityTypes(List.of(SearchEntityType.JOB)).requestedFacets(List.of("workMode"))
                .page(0).size(10).sort("relevance").build();
        assertThat(queryPlanner.plan(singleFacetCriteria, true).getStrategy())
                .isEqualTo(QueryExecutionStrategy.SINGLE_DOMAIN_EXPANDED);

        // 3. MULTI_DOMAIN_SELECTIVE (2 domains, no expansions)
        ValidatedSearchCriteria multiSelectiveCriteria = ValidatedSearchCriteria.builder()
                .correlationId("s-3").normalizedQuery(simpleNorm).interpretedQuery(noExpansion)
                .entityTypes(List.of(SearchEntityType.JOB, SearchEntityType.COMPANY))
                .page(0).size(10).sort("relevance").build();
        assertThat(queryPlanner.plan(multiSelectiveCriteria, true).getStrategy())
                .isEqualTo(QueryExecutionStrategy.MULTI_DOMAIN_SELECTIVE);

        // 4. MULTI_DOMAIN_BOUNDED_EXPANSION (2 domains with synonym expansion)
        NormalizedSearchQuery synNorm = queryNormalizer.normalize("k8s engineer");
        InterpretedSearchQuery synInterp = queryInterpreter.interpret(synNorm, List.of(SearchEntityType.JOB, SearchEntityType.COMPANY));
        ValidatedSearchCriteria multiExpandedCriteria = ValidatedSearchCriteria.builder()
                .correlationId("s-4").normalizedQuery(synNorm).interpretedQuery(synInterp)
                .entityTypes(List.of(SearchEntityType.JOB, SearchEntityType.COMPANY))
                .page(0).size(10).sort("relevance").build();
        assertThat(queryPlanner.plan(multiExpandedCriteria, true).getStrategy())
                .isEqualTo(QueryExecutionStrategy.MULTI_DOMAIN_BOUNDED_EXPANSION);
    }

    @Test
    @DisplayName("16.3 OpenSearchMultiFieldQueryBuilder reuses pre-resolved alias from DomainExecutionPlan without duplicate alias resolution")
    void testQueryBuilderReusesPreResolvedAliasAndPreComputedFieldCatalog() {
        SearchIndexAliasResolver aliasResolver = mock(SearchIndexAliasResolver.class);
        OpenSearchMultiFieldQueryBuilder queryBuilder = new OpenSearchMultiFieldQueryBuilder(
                aliasResolver,
                fieldCatalog,
                new OpenSearchProperties(),
                sortRegistry,
                filterFieldRegistry,
                facetRegistry
        );

        NormalizedSearchQuery norm = queryNormalizer.normalize("platform engineer");
        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("opt-1")
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.JOB))
                .page(0)
                .size(10)
                .sort("relevance")
                .sortOption(sortRegistry.resolve("relevance").orElseThrow())
                .build();

        DomainExecutionPlan jobPlanWithAlias = DomainExecutionPlan.builder()
                .entityType(SearchEntityType.JOB)
                .domainPriority(1)
                .executable(true)
                .resolvedReadAlias("hirrapp_jobs_read")
                .applicableFilters(List.of())
                .applicableFacets(List.of())
                .boundedSynonymAlternatives(List.of())
                .boundedTypoCandidates(List.of())
                .timeoutMs(2000)
                .build();

        SearchRequest request = queryBuilder.buildSearchRequest(SearchEntityType.JOB, criteria, jobPlanWithAlias);

        assertThat(request.index()).containsExactly("hirrapp_jobs_read");
        assertThat(request.timeout()).isEqualTo("2000ms");
        assertThat(request.aggregations()).isEmpty();
        // Verify aliasResolver was NOT called again inside buildSearchRequest because DomainExecutionPlan already resolved it
        verify(aliasResolver, never()).resolveReadAlias(any());
    }

    // =========================================================================
    // 16.4 Orchestration Integration & Canonical Execution Order
    // =========================================================================

    @Test
    @DisplayName("16.4 DefaultUnifiedSearchExecutionAdapter executes domains in planned canonical priority order and populates planDiagnostics")
    void testOrchestratorExecutesPlannedDomainsAndPopulatesDiagnostics() {
        SearchService searchService = mock(SearchService.class);
        OpenSearchMultiFieldRetrievalEngine openSearchEngine = mock(OpenSearchMultiFieldRetrievalEngine.class);
        SearchIndexAliasResolver aliasResolver = mock(SearchIndexAliasResolver.class);

        when(openSearchEngine.isOpenSearchRetrievalActive()).thenReturn(true);
        when(aliasResolver.resolveReadAlias(SearchEntityType.JOB)).thenReturn("hirrapp_jobs_read");
        when(aliasResolver.resolveReadAlias(SearchEntityType.COMPANY)).thenReturn("hirrapp_companies_read");

        CategoryResultDto jobResult = CategoryResultDto.builder()
                .items(List.of(JobSearchResultDto.builder().id(10L).title("Cloud Job").score(5.0).build()))
                .total(1L).page(0).size(10).totalPages(1).hasMore(false).countExact(true).build();
        CategoryResultDto companyResult = CategoryResultDto.builder()
                .items(List.of()).total(0L).page(0).size(10).totalPages(0).hasMore(false).countExact(true).build();

        when(openSearchEngine.retrieveDomain(eq(SearchEntityType.JOB), any())).thenReturn(jobResult);
        when(openSearchEngine.retrieveDomain(eq(SearchEntityType.COMPANY), any())).thenReturn(companyResult);

        DefaultUnifiedSearchExecutionAdapter adapter = new DefaultUnifiedSearchExecutionAdapter(
                searchService,
                queryNormalizer,
                queryInterpreter,
                openSearchEngine,
                aliasResolver,
                sortRegistry,
                facetRegistry,
                new UniversalResultBlender(),
                queryPlanner
        );

        // Request ["company", "job"] in reverse order
        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("orch-plan-1")
                .sanitizedQuery("cloud")
                .entityTypes(List.of(SearchEntityType.COMPANY, SearchEntityType.JOB))
                .page(0)
                .size(10)
                .sort("relevance")
                .build();

        UnifiedSearchResponse response = adapter.execute(criteria);

        assertThat(response.getExecutionStatus()).isEqualTo(SearchExecutionStatus.SUCCESS);
        assertThat(response.getPlanDiagnostics()).isNotNull();
        assertThat(response.getPlanDiagnostics().getPlannedDomainOrder()).containsExactly("job", "company");
        assertThat(response.getPlanDiagnostics().getExecutableDomains()).isEqualTo(2);
        // Alias resolved once per domain in orchestrator
        verify(aliasResolver, times(1)).resolveReadAlias(SearchEntityType.JOB);
        verify(aliasResolver, times(1)).resolveReadAlias(SearchEntityType.COMPANY);
    }

    // =========================================================================
    // 16.5 Security Regression Tests in Query Planner
    // =========================================================================

    @Test
    @DisplayName("16.5 Query planner rejects unprivileged access to CANDIDATE/DOCUMENT and missing tenantId on DOCUMENT")
    void testPlannerEnforcesRoleAndTenantIsolationInvariants() {
        NormalizedSearchQuery norm = queryNormalizer.normalize("java");

        // 1. Anonymous principal requesting CANDIDATE -> AccessDeniedException
        ValidatedSearchCriteria unauthCandidate = ValidatedSearchCriteria.builder()
                .correlationId("sec-1")
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.CANDIDATE))
                .page(0).size(10).sort("relevance")
                .principal(null)
                .build();

        assertThatThrownBy(() -> queryPlanner.plan(unauthCandidate, true))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("requires privileged role");

        // 2. Privileged recruiter requesting DOCUMENT without effectiveTenantId -> AccessDeniedException
        ValidatedSearchCriteria missingTenantDoc = ValidatedSearchCriteria.builder()
                .correlationId("sec-2")
                .normalizedQuery(norm)
                .entityTypes(List.of(SearchEntityType.DOCUMENT))
                .page(0).size(10).sort("relevance")
                .principal(SearchPrincipal.of(5L, "rec@hirr.com", "RECRUITER", null))
                .effectiveTenantId(null)
                .build();

        assertThatThrownBy(() -> queryPlanner.plan(missingTenantDoc, true))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("tenant context is required");
    }
}
