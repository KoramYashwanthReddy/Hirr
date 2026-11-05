package com.hyrrapp.search.api;

import com.hyrrapp.search.cache.SearchCacheKeyBuilder;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CategoryResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.FacetBucket;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.interpretation.DefaultSearchQueryInterpreter;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.interpretation.SearchQueryInterpreter;
import com.hyrrapp.search.interpretation.TypoRecoveryCandidate;
import com.hyrrapp.search.navigation.FacetGroupDto;
import com.hyrrapp.search.navigation.SearchFacetDefinition;
import com.hyrrapp.search.navigation.SearchFacetRegistry;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.navigation.SearchSortRegistry;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.normalization.SearchQueryNormalizer;
import com.hyrrapp.search.orchestration.DomainExecutionState;
import com.hyrrapp.search.orchestration.DomainExecutionSummary;
import com.hyrrapp.search.orchestration.UniversalResultBlender;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import com.hyrrapp.search.planning.DefaultSearchQueryPlanner;
import com.hyrrapp.search.planning.DomainExecutionPlan;
import com.hyrrapp.search.planning.SearchExecutionPlan;
import com.hyrrapp.search.planning.SearchQueryPlanner;
import com.hyrrapp.search.ranking.RankedDomainResult;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.SearchRelevanceRankingEngine;
import com.hyrrapp.search.ranking.candidate.CandidateRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.company.CompanyRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainResultProcessor;
import com.hyrrapp.search.ranking.document.DocumentRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.job.JobRelevanceRankingStrategy;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldRetrievalEngine;
import com.hyrrapp.search.retrieval.SearchIndexAliasResolver;
import com.hyrrapp.search.service.SearchService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Default execution adapter and universal search orchestrator for the HUSP Unified Search API
 * (Modules 18, 19, 20, 21, 22 & 23).
 *
 * <p>Coordinates multi-domain retrieval, isolates per-domain failures to support truthful
 * {@link SearchExecutionStatus#PARTIAL_SUCCESS} responses, normalizes domain hits into
 * {@link UniversalSearchHitDto}, performs identity-based deduplication, and blends results
 * deterministically via {@link UniversalResultBlender}.
 */
@Slf4j
@Service
public class DefaultUnifiedSearchExecutionAdapter implements UnifiedSearchExecutionPort {

    private static final Set<SearchEntityType> LOCAL_PROJECTION_DOMAINS = Set.of(
            SearchEntityType.JOB,
            SearchEntityType.COMPANY,
            SearchEntityType.CANDIDATE
    );

    private static final Set<SearchEntityType> OPENSEARCH_RETRIEVAL_DOMAINS = Set.of(
            SearchEntityType.JOB,
            SearchEntityType.COMPANY,
            SearchEntityType.CANDIDATE,
            SearchEntityType.DOCUMENT
    );

    private static final int LOCAL_SCAN_CAPACITY = 1000;
    private static final int MAX_BLENDED_RESULTS = 200;

    private final SearchService searchService;
    private final SearchQueryNormalizer queryNormalizer;
    private final SearchQueryInterpreter queryInterpreter;
    private final OpenSearchMultiFieldRetrievalEngine openSearchRetrievalEngine;
    private final SearchIndexAliasResolver aliasResolver;
    private final SearchSortRegistry sortRegistry;
    private final SearchFacetRegistry facetRegistry;
    private final UniversalResultBlender resultBlender;
    private final SearchQueryPlanner queryPlanner;
    private final SearchRelevanceRankingEngine rankingEngine;
    private final ObjectProvider<SearchCacheService> cacheServiceProvider;
    private final ObjectProvider<SearchCacheKeyBuilder> keyBuilderProvider;
    private volatile boolean executionAvailable = true;

    public DefaultUnifiedSearchExecutionAdapter(SearchService searchService) {
        this(
                searchService,
                new DefaultSearchQueryNormalizer(),
                new DefaultSearchQueryInterpreter(),
                null,
                null,
                new SearchSortRegistry(),
                new SearchFacetRegistry(),
                new UniversalResultBlender(),
                new DefaultSearchQueryPlanner(),
                null
        );
    }

    public DefaultUnifiedSearchExecutionAdapter(SearchService searchService, SearchQueryNormalizer queryNormalizer) {
        this(
                searchService,
                queryNormalizer,
                new DefaultSearchQueryInterpreter(),
                null,
                null,
                new SearchSortRegistry(),
                new SearchFacetRegistry(),
                new UniversalResultBlender(),
                new DefaultSearchQueryPlanner(),
                null
        );
    }

    public DefaultUnifiedSearchExecutionAdapter(
            SearchService searchService,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            OpenSearchMultiFieldRetrievalEngine openSearchRetrievalEngine,
            SearchIndexAliasResolver aliasResolver) {
        this(
                searchService,
                queryNormalizer,
                queryInterpreter,
                openSearchRetrievalEngine,
                aliasResolver,
                new SearchSortRegistry(),
                new SearchFacetRegistry(),
                new UniversalResultBlender(),
                new DefaultSearchQueryPlanner(),
                null
        );
    }

    public DefaultUnifiedSearchExecutionAdapter(
            SearchService searchService,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            OpenSearchMultiFieldRetrievalEngine openSearchRetrievalEngine,
            SearchIndexAliasResolver aliasResolver,
            SearchSortRegistry sortRegistry,
            SearchFacetRegistry facetRegistry) {
        this(
                searchService,
                queryNormalizer,
                queryInterpreter,
                openSearchRetrievalEngine,
                aliasResolver,
                sortRegistry,
                facetRegistry,
                new UniversalResultBlender(),
                new DefaultSearchQueryPlanner(),
                null
        );
    }

    public DefaultUnifiedSearchExecutionAdapter(
            SearchService searchService,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            OpenSearchMultiFieldRetrievalEngine openSearchRetrievalEngine,
            SearchIndexAliasResolver aliasResolver,
            SearchSortRegistry sortRegistry,
            SearchFacetRegistry facetRegistry,
            UniversalResultBlender resultBlender) {
        this(
                searchService,
                queryNormalizer,
                queryInterpreter,
                openSearchRetrievalEngine,
                aliasResolver,
                sortRegistry,
                facetRegistry,
                resultBlender,
                new DefaultSearchQueryPlanner(),
                null
        );
    }

    public DefaultUnifiedSearchExecutionAdapter(
            SearchService searchService,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            OpenSearchMultiFieldRetrievalEngine openSearchRetrievalEngine,
            SearchIndexAliasResolver aliasResolver,
            SearchSortRegistry sortRegistry,
            SearchFacetRegistry facetRegistry,
            UniversalResultBlender resultBlender,
            SearchQueryPlanner queryPlanner) {
        this(
                searchService,
                queryNormalizer,
                queryInterpreter,
                openSearchRetrievalEngine,
                aliasResolver,
                sortRegistry,
                facetRegistry,
                resultBlender,
                queryPlanner,
                null
        );
    }

    public DefaultUnifiedSearchExecutionAdapter(
            SearchService searchService,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            OpenSearchMultiFieldRetrievalEngine openSearchRetrievalEngine,
            SearchIndexAliasResolver aliasResolver,
            SearchSortRegistry sortRegistry,
            SearchFacetRegistry facetRegistry,
            UniversalResultBlender resultBlender,
            SearchQueryPlanner queryPlanner,
            SearchRelevanceRankingEngine rankingEngine) {
        this(
                searchService,
                queryNormalizer,
                queryInterpreter,
                openSearchRetrievalEngine,
                aliasResolver,
                sortRegistry,
                facetRegistry,
                resultBlender,
                queryPlanner,
                rankingEngine,
                null,
                null
        );
    }

    @Autowired
    public DefaultUnifiedSearchExecutionAdapter(
            SearchService searchService,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            OpenSearchMultiFieldRetrievalEngine openSearchRetrievalEngine,
            SearchIndexAliasResolver aliasResolver,
            SearchSortRegistry sortRegistry,
            SearchFacetRegistry facetRegistry,
            UniversalResultBlender resultBlender,
            SearchQueryPlanner queryPlanner,
            SearchRelevanceRankingEngine rankingEngine,
            ObjectProvider<SearchCacheService> cacheServiceProvider,
            ObjectProvider<SearchCacheKeyBuilder> keyBuilderProvider) {
        this.searchService = searchService;
        this.queryNormalizer = queryNormalizer;
        this.queryInterpreter = queryInterpreter;
        this.openSearchRetrievalEngine = openSearchRetrievalEngine;
        this.aliasResolver = aliasResolver;
        this.sortRegistry = sortRegistry;
        this.facetRegistry = facetRegistry;
        this.resultBlender = resultBlender;
        this.queryPlanner = queryPlanner != null ? queryPlanner : new DefaultSearchQueryPlanner();
        this.rankingEngine = rankingEngine != null
                ? rankingEngine
                : new SearchRelevanceRankingEngine(
                        new SearchRankingProperties(),
                        List.of(
                                new CandidateRelevanceRankingStrategy(),
                                new JobRelevanceRankingStrategy(),
                                new CompanyRelevanceRankingStrategy(),
                                new DocumentRelevanceRankingStrategy()
                        )
                );
        this.cacheServiceProvider = cacheServiceProvider;
        this.keyBuilderProvider = keyBuilderProvider;
    }

    public void setExecutionAvailable(boolean executionAvailable) {
        this.executionAvailable = executionAvailable;
    }

    @Override
    public boolean isAvailable() {
        return executionAvailable;
    }

    @Override
    public UnifiedSearchResponse execute(ValidatedSearchCriteria criteria) {
        if (!executionAvailable) {
            throw new SearchExecutionUnavailableException("Search execution engine is currently unavailable");
        }

        long orchestrationStartNanos = System.nanoTime();
        boolean useOpenSearch = openSearchRetrievalEngine != null && openSearchRetrievalEngine.isOpenSearchRetrievalActive();

        Map<String, Object> filters = criteria.getNormalizedFilterMap() != null
                ? criteria.getNormalizedFilterMap()
                : Map.of();
        NormalizedSearchQuery normalizedQuery = criteria.getNormalizedQuery() != null
                ? criteria.getNormalizedQuery()
                : queryNormalizer.normalize(criteria.getSanitizedQuery());

        if (!normalizedQuery.isValidSearchable()) {
            throw new SearchRequestValidationException("query",
                    normalizedQuery.getDiagnosticReason() != null
                            ? normalizedQuery.getDiagnosticReason()
                            : "Search query must contain at least one searchable term");
        }

        InterpretedSearchQuery interpretedQuery = criteria.getInterpretedQuery() != null
                ? criteria.getInterpretedQuery()
                : queryInterpreter.interpret(normalizedQuery, criteria.getEntityTypes());

        SearchSortOption sortOption = criteria.getSortOption() != null
                ? criteria.getSortOption()
                : sortRegistry.resolve(criteria.getSort()).orElseThrow(() ->
                        new SearchRequestValidationException("sort", "Unsupported sort parameter: '" + criteria.getSort() + "'"));

        ValidatedSearchCriteria effectiveCriteria = ValidatedSearchCriteria.builder()
                .correlationId(criteria.getCorrelationId())
                .sanitizedQuery(normalizedQuery.getCanonicalDisplayQuery())
                .normalizedQuery(normalizedQuery)
                .interpretedQuery(interpretedQuery)
                .entityTypes(criteria.getEntityTypes())
                .filters(criteria.getFilters())
                .normalizedFilterMap(filters)
                .page(criteria.getPage())
                .size(criteria.getSize())
                .sort(sortOption.getCanonicalKey())
                .sortOption(sortOption)
                .requestedFacets(criteria.getRequestedFacets() != null ? criteria.getRequestedFacets() : List.of())
                .effectiveTenantId(criteria.getEffectiveTenantId())
                .principal(criteria.getPrincipal())
                .build();

        // Module 43: Search Cache Lookup (Pre-execution, post-authorization)
        SearchCacheService cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        SearchCacheKeyBuilder keyBuilder = keyBuilderProvider != null ? keyBuilderProvider.getIfAvailable() : null;

        String cacheKey = (cacheService != null && keyBuilder != null) ? keyBuilder.buildUnifiedSearchKey(effectiveCriteria) : null;
        String authTier = (keyBuilder != null) ? keyBuilder.resolveAuthTier(effectiveCriteria.getPrincipal()) : "PUBLIC";

        if (cacheKey != null && cacheService != null) {
            Optional<UnifiedSearchResponse> cached = cacheService.get(
                    cacheKey,
                    UnifiedSearchResponse.class,
                    effectiveCriteria.getPrincipal(),
                    effectiveCriteria.getEffectiveTenantId(),
                    authTier
            );
            if (cached.isPresent()) {
                UnifiedSearchResponse cachedResp = cached.get();
                return cachedResp.toBuilder()
                        .correlationId(effectiveCriteria.getCorrelationId())
                        .build();
            }
        }

        // Build validated, complexity-bounded SearchExecutionPlan (Module 24)
        SearchExecutionPlan executionPlan = queryPlanner.plan(effectiveCriteria, useOpenSearch);

        String displayQuery = normalizedQuery.getCanonicalDisplayQuery();
        String matchingQuery = normalizedQuery.getNormalizedMatchingQuery();
        int page = effectiveCriteria.getPage();
        int size = effectiveCriteria.getSize();
        String sortKey = sortOption.getCanonicalKey();

        Map<String, CategoryResultDto> categories = new LinkedHashMap<>();
        Map<String, FacetGroupDto> aggregatedFacets = new LinkedHashMap<>();
        Map<String, DomainExecutionSummary> domainOutcomes = new LinkedHashMap<>();
        List<UniversalSearchHitDto> collectedNormalizedHits = new ArrayList<>();

        long totalCount = 0L;
        boolean allExact = true;
        boolean anyHasMore = false;
        int successfulDomainCount = 0;
        int nonSuccessDomainCount = 0;
        SearchExecutionUnavailableException lastUnavailableException = null;

        for (DomainExecutionPlan domainPlan : executionPlan.getDomainPlans()) {
            long domainStartNanos = System.nanoTime();
            SearchEntityType type = domainPlan.getEntityType();
            String typeCode = type.getCode();

            // 1. Check planned domain executability
            if (!domainPlan.isExecutable()) {
                nonSuccessDomainCount++;
                String msg = domainPlan.getSkipReason() != null
                        ? domainPlan.getSkipReason()
                        : "Search retrieval execution is not yet available for entity type '" + typeCode + "'";
                lastUnavailableException = new SearchExecutionUnavailableException(msg);
                domainOutcomes.put(typeCode, DomainExecutionSummary.builder()
                        .entityType(typeCode)
                        .state(DomainExecutionState.SKIPPED_UNSUPPORTED)
                        .returnedCount(0)
                        .durationMs(elapsedMs(domainStartNanos))
                        .diagnosticMessage(msg)
                        .build());
                continue;
            }

            // 2. Enforce overall orchestration time budget before dispatching additional domains
            long elapsedOrchestrationMs = elapsedMs(orchestrationStartNanos);
            if (successfulDomainCount > 0 && elapsedOrchestrationMs >= executionPlan.getTotalOrchestrationBudgetMs()) {
                nonSuccessDomainCount++;
                String budgetMsg = "Orchestration time budget (" + executionPlan.getTotalOrchestrationBudgetMs()
                        + "ms) exceeded before executing domain '" + typeCode + "'";
                lastUnavailableException = new SearchExecutionUnavailableException(budgetMsg);
                domainOutcomes.put(typeCode, DomainExecutionSummary.builder()
                        .entityType(typeCode)
                        .state(DomainExecutionState.TIMED_OUT)
                        .returnedCount(0)
                        .durationMs(0L)
                        .diagnosticMessage(budgetMsg)
                        .build());
                continue;
            }

            try {
                String resolvedReadAlias = aliasResolver != null ? aliasResolver.resolveReadAlias(type) : null;
                DomainExecutionPlan effectiveDomainPlan = resolvedReadAlias != null
                        ? DomainExecutionPlan.builder()
                                .entityType(domainPlan.getEntityType())
                                .domainPriority(domainPlan.getDomainPriority())
                                .executable(domainPlan.isExecutable())
                                .resolvedReadAlias(resolvedReadAlias)
                                .applicableFilters(domainPlan.getApplicableFilters())
                                .applicableFacets(domainPlan.getApplicableFacets())
                                .boundedSynonymAlternatives(domainPlan.getBoundedSynonymAlternatives())
                                .boundedTypoCandidates(domainPlan.getBoundedTypoCandidates())
                                .boundedFallbackQueries(domainPlan.getBoundedFallbackQueries())
                                .candidateRetrievalLimit(domainPlan.getCandidateRetrievalLimit())
                                .timeoutMs(domainPlan.getTimeoutMs())
                                .mandatoryTenantFilterRequired(domainPlan.isMandatoryTenantFilterRequired())
                                .effectiveTenantId(domainPlan.getEffectiveTenantId())
                                .build()
                        : domainPlan;

                ValidatedSearchCriteria domainScopedCriteria = effectiveCriteria.toBuilder()
                        .activeDomainPlan(effectiveDomainPlan)
                        .build();

                CategoryResultDto domainResult = useOpenSearch
                        ? openSearchRetrievalEngine.retrieveDomain(type, domainScopedCriteria)
                        : executeLocalProjectionDomain(type, matchingQuery, effectiveDomainPlan, domainScopedCriteria);

                long durationMs = elapsedMs(domainStartNanos);
                List<?> rawItems = domainResult.getItems() != null ? domainResult.getItems() : List.of();
                if (useOpenSearch) {
                    RankedDomainResult<?> rankedResult = rankingEngine.rankDomainItems(type, rawItems, domainScopedCriteria);
                    rawItems = rankedResult.getRankedItems();
                    domainResult.setItems(rawItems);
                }

                categories.put(categoryKeyFor(type), domainResult);
                totalCount += domainResult.getTotal();
                successfulDomainCount++;

                if (Boolean.FALSE.equals(domainResult.getCountExact())) {
                    allExact = false;
                }
                if (Boolean.TRUE.equals(domainResult.getHasMore())) {
                    anyHasMore = true;
                }
                if (domainResult.getFacets() != null) {
                    mergeFacetGroups(aggregatedFacets, domainResult.getFacets());
                }

                List<UniversalSearchHitDto> domainHits = resultBlender.normalizeDomainItems(type, rawItems);
                collectedNormalizedHits.addAll(domainHits);

                DomainExecutionState state = domainResult.getTotal() > 0
                        ? DomainExecutionState.SUCCESS
                        : DomainExecutionState.SUCCESS_EMPTY;

                domainOutcomes.put(typeCode, DomainExecutionSummary.builder()
                        .entityType(typeCode)
                        .state(state)
                        .totalMatched(domainResult.getTotal())
                        .returnedCount(domainHits.size())
                        .durationMs(durationMs)
                        .build());

            } catch (AccessDeniedException | SearchRequestValidationException ex) {
                // Security and validation failures must never be swallowed as partial results
                throw ex;
            } catch (SearchExecutionUnavailableException ex) {
                nonSuccessDomainCount++;
                lastUnavailableException = ex;
                long durationMs = elapsedMs(domainStartNanos);
                DomainExecutionState failureState = (ex.getMessage() != null && ex.getMessage().toLowerCase(Locale.ROOT).contains("timed out"))
                        ? DomainExecutionState.TIMED_OUT
                        : DomainExecutionState.FAILED;
                domainOutcomes.put(typeCode, DomainExecutionSummary.builder()
                        .entityType(typeCode)
                        .state(failureState)
                        .returnedCount(0)
                        .durationMs(durationMs)
                        .diagnosticMessage(ex.getMessage())
                        .build());
            } catch (Exception ex) {
                nonSuccessDomainCount++;
                lastUnavailableException = new SearchExecutionUnavailableException(
                        "Unexpected failure while searching domain '" + typeCode + "'"
                );
                domainOutcomes.put(typeCode, DomainExecutionSummary.builder()
                        .entityType(typeCode)
                        .state(DomainExecutionState.FAILED)
                        .returnedCount(0)
                        .durationMs(elapsedMs(domainStartNanos))
                        .diagnosticMessage("Domain search execution failed")
                        .build());
            }
        }

        // If ZERO requested domains succeeded, propagate SearchExecutionUnavailableException (HTTP 503)
        if (successfulDomainCount == 0) {
            throw lastUnavailableException != null
                    ? lastUnavailableException
                    : new SearchExecutionUnavailableException("All requested search domains failed or are unavailable");
        }

        boolean partialResults = nonSuccessDomainCount > 0;
        if (partialResults) {
            allExact = false;
        }

        SearchExecutionStatus overallStatus = partialResults
                ? SearchExecutionStatus.PARTIAL_SUCCESS
                : SearchExecutionStatus.SUCCESS;

        int maxBlended = Math.min(MAX_BLENDED_RESULTS, Math.max(size, successfulDomainCount * size));
        CrossDomainResultProcessor.ProcessingResult blendOutcome = resultBlender.processCrossDomainResults(
                collectedNormalizedHits,
                sortOption,
                maxBlended,
                effectiveCriteria.getEntityTypes() != null ? effectiveCriteria.getEntityTypes().size() : 1,
                effectiveCriteria.getEffectiveTenantId()
        );
        List<UniversalSearchHitDto> blendedResults = blendOutcome.blendedHits();

        List<String> requestedTypeNames = effectiveCriteria.getEntityTypes().stream()
                .map(SearchEntityType::getCode)
                .toList();

        log.info("HUSP Universal Search Orchestration [correlationId={}, strategy={}, complexityScore={}, domains={}, status={}, partial={}, blendedHits={}]",
                effectiveCriteria.getCorrelationId(),
                executionPlan.getStrategy(),
                executionPlan.getComplexityEstimate().getComputedComplexityScore(),
                requestedTypeNames.size(),
                overallStatus,
                partialResults,
                blendedResults.size());

        UnifiedSearchResponse response = UnifiedSearchResponse.builder()
                .correlationId(effectiveCriteria.getCorrelationId())
                .query(displayQuery)
                .requestedEntityTypes(requestedTypeNames)
                .executionStatus(overallStatus)
                .partialResults(partialResults)
                .totalCount(totalCount)
                .blendedResultCount(blendedResults.size())
                .countExact(allExact)
                .hasMore(anyHasMore)
                .page(page)
                .size(size)
                .sort(sortKey)
                .sortDirection(sortOption.getDirection())
                .appliedFilters(filters.isEmpty() ? Map.of() : filters)
                .facets(aggregatedFacets.isEmpty() ? null : aggregatedFacets)
                .domainOutcomes(domainOutcomes)
                .planDiagnostics(executionPlan.getDiagnostics())
                .crossDomainDiagnostics(blendOutcome.diagnostics())
                .blendedResults(blendedResults)
                .categories(categories)
                .build();

        // Module 43: Cache successful search results
        if (cacheKey != null && cacheService != null && overallStatus == SearchExecutionStatus.SUCCESS) {
            cacheService.put(cacheKey, response, 0, effectiveCriteria.getEffectiveTenantId(), authTier);
        }

        return response;
    }

    @SuppressWarnings("unchecked")
    private CategoryResultDto executeLocalProjectionDomain(
            SearchEntityType type,
            String matchingQuery,
            DomainExecutionPlan domainPlan,
            ValidatedSearchCriteria criteria) {

        int page = criteria.getPage();
        int size = criteria.getSize();
        int scanCapacity = domainPlan != null && domainPlan.getCandidateRetrievalLimit() > 0
                ? domainPlan.getCandidateRetrievalLimit()
                : LOCAL_SCAN_CAPACITY;
        SearchSortOption sortOpt = criteria.getSortOption();
        List<SearchFilterCriterion> structuredFilters = domainPlan != null
                ? domainPlan.getApplicableFilters()
                : (criteria.getFilters() != null ? criteria.getFilters() : List.of());
        List<String> requestedFacets = domainPlan != null
                ? domainPlan.getApplicableFacets()
                : (criteria.getRequestedFacets() != null ? criteria.getRequestedFacets() : List.of());
        List<String> fallbackAlternativeQueries = domainPlan != null
                ? domainPlan.getBoundedFallbackQueries()
                : collectBoundedAlternatives(criteria.getInterpretedQuery());

        switch (type) {
            case JOB -> {
                CategoryResultDto raw = searchService.searchJobs(
                        matchingQuery, null, null, null, null,
                        null, null, null, null, null, null,
                        null, sortOpt.getCanonicalKey(), 0, scanCapacity
                );
                for (String alt : fallbackAlternativeQueries) {
                    if (raw.getItems() != null && !raw.getItems().isEmpty()) break;
                    raw = searchService.searchJobs(
                            alt, null, null, null, null,
                            null, null, null, null, null, null,
                            null, sortOpt.getCanonicalKey(), 0, scanCapacity
                    );
                }
                List<JobSearchResultDto> filteredJobs = ((List<JobSearchResultDto>) raw.getItems()).stream()
                        .filter(j -> matchesJobFilters(j, structuredFilters, criteria.getNormalizedFilterMap()))
                        .toList();
                List<JobSearchResultDto> matchedJobs = sortOpt.isRelevanceSort()
                        ? rankingEngine.rankDomainItems(type, filteredJobs, criteria).getRankedItems()
                        : rankingEngine.rankDomainItems(
                                type,
                                filteredJobs.stream().sorted(buildJobDtoComparator(sortOpt)).toList(),
                                criteria
                        ).getRankedItems();

                Map<String, FacetGroupDto> facets = computeLocalJobFacets(matchedJobs, requestedFacets);
                return paginateAndBuildCategoryResult(matchedJobs, page, size, facets);
            }
            case COMPANY -> {
                CategoryResultDto raw = searchService.searchCompanies(
                        matchingQuery, null, null, 0, scanCapacity
                );
                for (String alt : fallbackAlternativeQueries) {
                    if (raw.getItems() != null && !raw.getItems().isEmpty()) break;
                    raw = searchService.searchCompanies(alt, null, null, 0, scanCapacity);
                }
                List<CompanySearchResultDto> filteredCompanies = ((List<CompanySearchResultDto>) raw.getItems()).stream()
                        .filter(c -> matchesCompanyFilters(c, structuredFilters, criteria.getNormalizedFilterMap()))
                        .toList();
                List<CompanySearchResultDto> matchedCompanies = sortOpt.isRelevanceSort()
                        ? rankingEngine.rankDomainItems(type, filteredCompanies, criteria).getRankedItems()
                        : rankingEngine.rankDomainItems(
                                type,
                                filteredCompanies.stream().sorted(buildCompanyDtoComparator(sortOpt)).toList(),
                                criteria
                        ).getRankedItems();

                Map<String, FacetGroupDto> facets = computeLocalCompanyFacets(matchedCompanies, requestedFacets);
                return paginateAndBuildCategoryResult(matchedCompanies, page, size, facets);
            }
            case CANDIDATE -> {
                CategoryResultDto raw = searchService.searchCandidates(
                        matchingQuery, null, null, null, 0, scanCapacity, criteria.getPrincipal()
                );
                for (String alt : fallbackAlternativeQueries) {
                    if (raw.getItems() != null && !raw.getItems().isEmpty()) break;
                    raw = searchService.searchCandidates(
                            alt, null, null, null, 0, scanCapacity, criteria.getPrincipal()
                    );
                }
                List<CandidateSearchResultDto> filteredCandidates = ((List<CandidateSearchResultDto>) raw.getItems()).stream()
                        .filter(c -> matchesCandidateFilters(c, structuredFilters, criteria.getNormalizedFilterMap()))
                        .toList();
                List<CandidateSearchResultDto> matchedCandidates = sortOpt.isRelevanceSort()
                        ? rankingEngine.rankDomainItems(type, filteredCandidates, criteria).getRankedItems()
                        : rankingEngine.rankDomainItems(
                                type,
                                filteredCandidates.stream().sorted(buildCandidateDtoComparator(sortOpt)).toList(),
                                criteria
                        ).getRankedItems();

                Map<String, FacetGroupDto> facets = computeLocalCandidateFacets(matchedCandidates, requestedFacets);
                return paginateAndBuildCategoryResult(matchedCandidates, page, size, facets);
            }
            default -> throw new SearchExecutionUnavailableException(
                    "Search retrieval execution is not yet available for entity type '" + type.getCode() + "'"
            );
        }
    }

    private <T> CategoryResultDto paginateAndBuildCategoryResult(
            List<T> allMatched,
            int page,
            int size,
            Map<String, FacetGroupDto> facets) {

        long total = allMatched.size();
        int from = Math.min(page * size, allMatched.size());
        int to = Math.min(from + size, allMatched.size());
        List<T> pageItems = allMatched.subList(from, to);
        int totalPages = size > 0 ? (int) Math.ceil((double) total / size) : 0;
        boolean hasMore = ((long) (page + 1) * size) < total;

        return CategoryResultDto.builder()
                .items(pageItems)
                .total(total)
                .page(page)
                .size(size)
                .totalPages(totalPages)
                .hasMore(hasMore)
                .countExact(true)
                .facets(facets.isEmpty() ? null : facets)
                .build();
    }

    private boolean matchesJobFilters(
            JobSearchResultDto job,
            List<SearchFilterCriterion> filters,
            Map<String, Object> fallbackMap) {

        if (!filters.isEmpty()) {
            for (SearchFilterCriterion c : filters) {
                SearchFilterOperator op = SearchFilterOperator.fromString(c.getOperator());
                Object val = c.getValue();
                boolean ok = switch (c.getField()) {
                    case "workMode" -> matchStringScalar(job.getWorkMode(), op, val, true);
                    case "employmentType" -> matchStringScalar(job.getEmploymentType(), op, val, true);
                    case "experienceLevel" -> matchStringScalar(job.getExperienceLevel(), op, val, true);
                    case "status" -> matchStringScalar(job.getStatus(), op, val, true);
                    case "location" -> matchStringScalar(job.getLocation(), op, val, false);
                    case "department" -> matchStringScalar(job.getDepartment(), op, val, false);
                    case "company" -> matchStringScalar(job.getCompanyName(), op, val, false);
                    case "skills" -> matchStringList(job.getSkills(), op, val);
                    case "companyId" -> matchLongScalar(job.getCompanyId(), op, val);
                    case "easyApply" -> matchBooleanScalar(job.getEasyApply(), val);
                    case "salaryMin" -> matchSalaryMinFilter(job, op, val);
                    case "salaryMax" -> matchSalaryMaxFilter(job, op, val);
                    default -> true;
                };
                if (!ok) return false;
            }
            return true;
        }

        if (fallbackMap != null && !fallbackMap.isEmpty()) {
            for (Map.Entry<String, Object> e : fallbackMap.entrySet()) {
                Object val = e.getValue();
                if (val == null) continue;
                SearchFilterOperator op = (val instanceof Collection<?>) ? SearchFilterOperator.IN
                        : ("salaryMin".equals(e.getKey()) ? SearchFilterOperator.GTE
                        : ("salaryMax".equals(e.getKey()) ? SearchFilterOperator.LTE : SearchFilterOperator.EQ));
                if (!matchesJobFilters(job, List.of(SearchFilterCriterion.builder().field(e.getKey()).operator(op.name()).value(val).build()), Map.of())) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean matchesCompanyFilters(
            CompanySearchResultDto company,
            List<SearchFilterCriterion> filters,
            Map<String, Object> fallbackMap) {

        if (!filters.isEmpty()) {
            for (SearchFilterCriterion c : filters) {
                SearchFilterOperator op = SearchFilterOperator.fromString(c.getOperator());
                Object val = c.getValue();
                boolean ok = switch (c.getField()) {
                    case "industry" -> matchStringScalar(company.getIndustry(), op, val, false);
                    case "location" -> matchStringScalar(company.getLocation(), op, val, false);
                    case "sizeRange" -> matchStringScalar(company.getSizeRange(), op, val, true);
                    case "verified" -> matchBooleanScalar(company.getVerified(), val);
                    default -> true;
                };
                if (!ok) return false;
            }
            return true;
        }
        if (fallbackMap != null && !fallbackMap.isEmpty()) {
            for (Map.Entry<String, Object> e : fallbackMap.entrySet()) {
                Object val = e.getValue();
                if (val == null) continue;
                SearchFilterOperator op = (val instanceof Collection<?>) ? SearchFilterOperator.IN : SearchFilterOperator.EQ;
                if (!matchesCompanyFilters(company, List.of(SearchFilterCriterion.builder().field(e.getKey()).operator(op.name()).value(val).build()), Map.of())) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean matchesCandidateFilters(
            CandidateSearchResultDto candidate,
            List<SearchFilterCriterion> filters,
            Map<String, Object> fallbackMap) {

        if (!filters.isEmpty()) {
            for (SearchFilterCriterion c : filters) {
                SearchFilterOperator op = SearchFilterOperator.fromString(c.getOperator());
                Object val = c.getValue();
                boolean ok = switch (c.getField()) {
                    case "location" -> matchStringScalar(candidate.getLocation(), op, val, false);
                    case "skills" -> matchStringList(candidate.getSkills(), op, val);
                    case "experienceYears" -> matchIntComparison(candidate.getExperienceYears(), op, val);
                    default -> true;
                };
                if (!ok) return false;
            }
            return true;
        }
        if (fallbackMap != null && !fallbackMap.isEmpty()) {
            for (Map.Entry<String, Object> e : fallbackMap.entrySet()) {
                Object val = e.getValue();
                if (val == null) continue;
                SearchFilterOperator op = (val instanceof Collection<?>) ? SearchFilterOperator.IN
                        : ("experienceYears".equals(e.getKey()) ? SearchFilterOperator.GTE : SearchFilterOperator.EQ);
                if (!matchesCandidateFilters(candidate, List.of(SearchFilterCriterion.builder().field(e.getKey()).operator(op.name()).value(val).build()), Map.of())) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean matchStringScalar(String actual, SearchFilterOperator op, Object expected, boolean exactOnly) {
        if (actual == null) return false;
        if (op == SearchFilterOperator.IN && expected instanceof Collection<?> col) {
            return col.stream().anyMatch(item -> matchSingleString(actual, String.valueOf(item), exactOnly));
        }
        return matchSingleString(actual, String.valueOf(expected), exactOnly);
    }

    private boolean matchSingleString(String actual, String expected, boolean exactOnly) {
        String a = actual.trim().toLowerCase(Locale.ROOT);
        String e = expected.trim().toLowerCase(Locale.ROOT);
        return exactOnly ? a.equals(e) : a.contains(e);
    }

    private boolean matchStringList(List<String> actualList, SearchFilterOperator op, Object expected) {
        if (actualList == null || actualList.isEmpty()) return false;
        Set<String> lowerActuals = actualList.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        if (op == SearchFilterOperator.IN && expected instanceof Collection<?> col) {
            return col.stream()
                    .map(item -> String.valueOf(item).trim().toLowerCase(Locale.ROOT))
                    .anyMatch(lowerActuals::contains);
        }
        String exp = String.valueOf(expected).trim().toLowerCase(Locale.ROOT);
        return lowerActuals.stream().anyMatch(s -> s.equals(exp) || s.contains(exp));
    }

    private boolean matchLongScalar(Long actual, SearchFilterOperator op, Object expected) {
        if (actual == null) return false;
        if (op == SearchFilterOperator.IN && expected instanceof Collection<?> col) {
            return col.stream().anyMatch(item -> item instanceof Number n && actual.longValue() == n.longValue());
        }
        if (expected instanceof Number n) {
            return actual.longValue() == n.longValue();
        }
        return false;
    }

    private boolean matchBooleanScalar(Boolean actual, Object expected) {
        if (actual == null) return false;
        if (expected instanceof Boolean b) {
            return actual.equals(b);
        }
        return actual.equals(Boolean.parseBoolean(String.valueOf(expected)));
    }

    private boolean matchSalaryMinFilter(JobSearchResultDto job, SearchFilterOperator op, Object expected) {
        if (!(expected instanceof Number n)) return false;
        int threshold = n.intValue();
        Integer salMax = job.getSalaryMax() != null ? job.getSalaryMax() : job.getSalaryMin();
        if (salMax == null) return false;
        return switch (op) {
            case EQ -> salMax == threshold || (job.getSalaryMin() != null && job.getSalaryMin() == threshold);
            case GTE -> salMax >= threshold;
            case LTE -> salMax <= threshold;
            default -> false;
        };
    }

    private boolean matchSalaryMaxFilter(JobSearchResultDto job, SearchFilterOperator op, Object expected) {
        if (!(expected instanceof Number n)) return false;
        int threshold = n.intValue();
        Integer salMin = job.getSalaryMin() != null ? job.getSalaryMin() : job.getSalaryMax();
        if (salMin == null) return false;
        return switch (op) {
            case EQ -> salMin == threshold || (job.getSalaryMax() != null && job.getSalaryMax() == threshold);
            case LTE -> salMin <= threshold;
            case GTE -> salMin >= threshold;
            default -> false;
        };
    }

    private boolean matchIntComparison(Integer actual, SearchFilterOperator op, Object expected) {
        if (actual == null || !(expected instanceof Number n)) return false;
        int target = n.intValue();
        return switch (op) {
            case EQ -> actual == target;
            case GTE -> actual >= target;
            case LTE -> actual <= target;
            default -> false;
        };
    }

    private Comparator<JobSearchResultDto> buildJobDtoComparator(SearchSortOption sortOpt) {
        Comparator<JobSearchResultDto> tie = Comparator.comparing(
                j -> j.getId() != null ? j.getId() : Long.MAX_VALUE
        );
        return switch (sortOpt.getCanonicalKey()) {
            case "date_desc" -> Comparator.comparing(
                    (JobSearchResultDto j) -> j.getPostedAt() != null ? j.getPostedAt() : LocalDateTime.MIN
            ).reversed().thenComparing(tie);
            case "date_asc" -> Comparator.comparing(
                    (JobSearchResultDto j) -> j.getPostedAt() != null ? j.getPostedAt() : LocalDateTime.MAX
            ).thenComparing(tie);
            case "salary_desc" -> Comparator.comparing(
                    (JobSearchResultDto j) -> j.getSalaryMax() != null ? j.getSalaryMax() : Integer.MIN_VALUE
            ).reversed().thenComparing(tie);
            case "salary_asc" -> Comparator.comparing(
                    (JobSearchResultDto j) -> j.getSalaryMin() != null ? j.getSalaryMin() : Integer.MAX_VALUE
            ).thenComparing(tie);
            case "title_asc" -> Comparator.comparing(
                    (JobSearchResultDto j) -> j.getTitle() != null ? j.getTitle().toLowerCase(Locale.ROOT) : "\uffff"
            ).thenComparing(tie);
            case "title_desc" -> Comparator.comparing(
                    (JobSearchResultDto j) -> j.getTitle() != null ? j.getTitle().toLowerCase(Locale.ROOT) : ""
            ).reversed().thenComparing(tie);
            case "applicants_desc" -> Comparator.comparing(
                    (JobSearchResultDto j) -> j.getApplicantCount() != null ? j.getApplicantCount() : Integer.MIN_VALUE
            ).reversed().thenComparing(tie);
            default -> Comparator.comparingDouble((JobSearchResultDto j) -> safeScoreForSort(j.getScore())).reversed().thenComparing(tie);
        };
    }

    private Comparator<CompanySearchResultDto> buildCompanyDtoComparator(SearchSortOption sortOpt) {
        Comparator<CompanySearchResultDto> tie = Comparator.comparing(
                c -> c.getId() != null ? c.getId() : Long.MAX_VALUE
        );
        return switch (sortOpt.getCanonicalKey()) {
            case "title_asc" -> Comparator.comparing(
                    (CompanySearchResultDto c) -> c.getName() != null ? c.getName().toLowerCase(Locale.ROOT) : "\uffff"
            ).thenComparing(tie);
            case "title_desc" -> Comparator.comparing(
                    (CompanySearchResultDto c) -> c.getName() != null ? c.getName().toLowerCase(Locale.ROOT) : ""
            ).reversed().thenComparing(tie);
            case "active_jobs_desc" -> Comparator.comparing(
                    (CompanySearchResultDto c) -> c.getActiveJobsCount() != null ? c.getActiveJobsCount() : Integer.MIN_VALUE
            ).reversed().thenComparing(tie);
            default -> Comparator.comparingDouble((CompanySearchResultDto c) -> safeScoreForSort(c.getScore())).reversed().thenComparing(tie);
        };
    }

    private Comparator<CandidateSearchResultDto> buildCandidateDtoComparator(SearchSortOption sortOpt) {
        Comparator<CandidateSearchResultDto> tie = Comparator.comparing(
                c -> c.getId() != null ? c.getId() : Long.MAX_VALUE
        );
        return switch (sortOpt.getCanonicalKey()) {
            case "title_asc" -> Comparator.comparing(
                    (CandidateSearchResultDto c) -> c.getFullName() != null ? c.getFullName().toLowerCase(Locale.ROOT) : "\uffff"
            ).thenComparing(tie);
            case "title_desc" -> Comparator.comparing(
                    (CandidateSearchResultDto c) -> c.getFullName() != null ? c.getFullName().toLowerCase(Locale.ROOT) : ""
            ).reversed().thenComparing(tie);
            case "experience_desc" -> Comparator.comparing(
                    (CandidateSearchResultDto c) -> c.getExperienceYears() != null ? c.getExperienceYears() : Integer.MIN_VALUE
            ).reversed().thenComparing(tie);
            case "experience_asc" -> Comparator.comparing(
                    (CandidateSearchResultDto c) -> c.getExperienceYears() != null ? c.getExperienceYears() : Integer.MAX_VALUE
            ).thenComparing(tie);
            default -> Comparator.comparingDouble((CandidateSearchResultDto c) -> safeScoreForSort(c.getScore())).reversed().thenComparing(tie);
        };
    }

    private Comparator<DocumentSearchResultDto> buildDocumentDtoComparator(SearchSortOption sortOpt) {
        Comparator<DocumentSearchResultDto> tie = Comparator.comparing(
                d -> d.getId() != null ? d.getId() : Long.MAX_VALUE
        );
        return switch (sortOpt.getCanonicalKey()) {
            case "date_desc" -> Comparator.comparing(
                    (DocumentSearchResultDto d) -> d.getUpdatedAt() != null ? d.getUpdatedAt() : LocalDateTime.MIN
            ).reversed().thenComparing(tie);
            case "date_asc" -> Comparator.comparing(
                    (DocumentSearchResultDto d) -> d.getUpdatedAt() != null ? d.getUpdatedAt() : LocalDateTime.MAX
            ).thenComparing(tie);
            case "title_asc" -> Comparator.comparing(
                    (DocumentSearchResultDto d) -> d.getTitle() != null ? d.getTitle().toLowerCase(Locale.ROOT) : "\uffff"
            ).thenComparing(tie);
            case "title_desc" -> Comparator.comparing(
                    (DocumentSearchResultDto d) -> d.getTitle() != null ? d.getTitle().toLowerCase(Locale.ROOT) : ""
            ).reversed().thenComparing(tie);
            case "file_size_desc" -> Comparator.comparing(
                    (DocumentSearchResultDto d) -> d.getFileSize() != null ? d.getFileSize() : Long.MIN_VALUE
            ).reversed().thenComparing(tie);
            case "file_size_asc" -> Comparator.comparing(
                    (DocumentSearchResultDto d) -> d.getFileSize() != null ? d.getFileSize() : Long.MAX_VALUE
            ).thenComparing(tie);
            default -> Comparator.comparingDouble((DocumentSearchResultDto d) -> safeScoreForSort(d.getScore())).reversed().thenComparing(tie);
        };
    }

    private double safeScoreForSort(Double score) {
        if (score == null || Double.isNaN(score) || Double.isInfinite(score) || score < 0.0d) {
            return -1.0d;
        }
        return score;
    }

    private Map<String, FacetGroupDto> computeLocalJobFacets(
            List<JobSearchResultDto> matchedJobs,
            List<String> requestedFacets) {

        List<SearchFacetDefinition> defs = facetRegistry.getFacetsForEntity(SearchEntityType.JOB, requestedFacets);
        if (defs.isEmpty()) return Map.of();

        Map<String, FacetGroupDto> result = new LinkedHashMap<>();
        for (SearchFacetDefinition def : defs) {
            Map<String, Long> counts = new LinkedHashMap<>();
            for (JobSearchResultDto j : matchedJobs) {
                switch (def.getPublicFacetKey()) {
                    case "workMode" -> incrementBucket(counts, j.getWorkMode(), true);
                    case "employmentType" -> incrementBucket(counts, j.getEmploymentType(), true);
                    case "experienceLevel" -> incrementBucket(counts, j.getExperienceLevel(), true);
                    case "location" -> incrementBucket(counts, j.getLocation(), false);
                    case "department" -> incrementBucket(counts, j.getDepartment(), false);
                    case "company" -> incrementBucket(counts, j.getCompanyName(), false);
                    case "skills" -> {
                        if (j.getSkills() != null) {
                            for (String s : j.getSkills()) {
                                incrementBucket(counts, s, false);
                            }
                        }
                    }
                    default -> {}
                }
            }
            result.put(def.getPublicFacetKey(), buildFacetGroupDto(def, counts));
        }
        return result;
    }

    private Map<String, FacetGroupDto> computeLocalCompanyFacets(
            List<CompanySearchResultDto> matchedCompanies,
            List<String> requestedFacets) {

        List<SearchFacetDefinition> defs = facetRegistry.getFacetsForEntity(SearchEntityType.COMPANY, requestedFacets);
        if (defs.isEmpty()) return Map.of();

        Map<String, FacetGroupDto> result = new LinkedHashMap<>();
        for (SearchFacetDefinition def : defs) {
            Map<String, Long> counts = new LinkedHashMap<>();
            for (CompanySearchResultDto c : matchedCompanies) {
                switch (def.getPublicFacetKey()) {
                    case "industry" -> incrementBucket(counts, c.getIndustry(), false);
                    case "location" -> incrementBucket(counts, c.getLocation(), false);
                    case "sizeRange" -> incrementBucket(counts, c.getSizeRange(), false);
                    default -> {}
                }
            }
            result.put(def.getPublicFacetKey(), buildFacetGroupDto(def, counts));
        }
        return result;
    }

    private Map<String, FacetGroupDto> computeLocalCandidateFacets(
            List<CandidateSearchResultDto> matchedCandidates,
            List<String> requestedFacets) {

        List<SearchFacetDefinition> defs = facetRegistry.getFacetsForEntity(SearchEntityType.CANDIDATE, requestedFacets);
        if (defs.isEmpty()) return Map.of();

        Map<String, FacetGroupDto> result = new LinkedHashMap<>();
        for (SearchFacetDefinition def : defs) {
            Map<String, Long> counts = new LinkedHashMap<>();
            for (CandidateSearchResultDto c : matchedCandidates) {
                switch (def.getPublicFacetKey()) {
                    case "location" -> incrementBucket(counts, c.getLocation(), false);
                    case "skills" -> {
                        if (c.getSkills() != null) {
                            for (String s : c.getSkills()) {
                                incrementBucket(counts, s, false);
                            }
                        }
                    }
                    default -> {}
                }
            }
            result.put(def.getPublicFacetKey(), buildFacetGroupDto(def, counts));
        }
        return result;
    }

    private void incrementBucket(Map<String, Long> counts, String rawVal, boolean uppercase) {
        if (rawVal == null || rawVal.isBlank()) return;
        String key = uppercase ? rawVal.trim().toUpperCase(Locale.ROOT) : rawVal.trim();
        counts.merge(key, 1L, Long::sum);
    }

    private FacetGroupDto buildFacetGroupDto(SearchFacetDefinition def, Map<String, Long> counts) {
        int limit = Math.min(def.getMaxBuckets(), SearchFacetRegistry.MAX_BUCKETS_PER_FACET);
        List<FacetBucket> buckets = counts.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Comparator.comparingLong(Map.Entry<String, Long>::getValue).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(limit)
                .map(e -> FacetBucket.builder()
                        .key(e.getKey())
                        .label(e.getKey())
                        .count(e.getValue())
                        .build())
                .toList();

        return FacetGroupDto.builder()
                .facetKey(def.getPublicFacetKey())
                .label(def.getDisplayLabel())
                .maxBuckets(limit)
                .buckets(buckets)
                .build();
    }

    private void mergeFacetGroups(Map<String, FacetGroupDto> target, Map<String, FacetGroupDto> source) {
        for (Map.Entry<String, FacetGroupDto> entry : source.entrySet()) {
            String key = entry.getKey();
            FacetGroupDto incoming = entry.getValue();
            if (!target.containsKey(key)) {
                target.put(key, incoming);
            } else {
                FacetGroupDto existing = target.get(key);
                Map<String, Long> mergedCounts = new LinkedHashMap<>();
                for (FacetBucket b : existing.getBuckets()) {
                    mergedCounts.merge(b.getKey(), b.getCount(), Long::sum);
                }
                for (FacetBucket b : incoming.getBuckets()) {
                    mergedCounts.merge(b.getKey(), b.getCount(), Long::sum);
                }
                int limit = existing.getMaxBuckets();
                List<FacetBucket> mergedBuckets = mergedCounts.entrySet().stream()
                        .sorted(Comparator.comparingLong(Map.Entry<String, Long>::getValue).reversed()
                                .thenComparing(Map.Entry::getKey))
                        .limit(limit)
                        .map(e -> FacetBucket.builder().key(e.getKey()).label(e.getKey()).count(e.getValue()).build())
                        .toList();
                target.put(key, FacetGroupDto.builder()
                        .facetKey(key)
                        .label(existing.getLabel())
                        .maxBuckets(limit)
                        .buckets(mergedBuckets)
                        .build());
            }
        }
    }

    private List<String> collectBoundedAlternatives(InterpretedSearchQuery interpretedQuery) {
        if (interpretedQuery == null || !interpretedQuery.hasAlternatives()) {
            return List.of();
        }
        List<String> alternatives = new ArrayList<>();
        if (interpretedQuery.getSynonymAlternatives() != null) {
            alternatives.addAll(interpretedQuery.getSynonymAlternatives());
        }
        if (interpretedQuery.getTypoRecoveryCandidates() != null) {
            for (TypoRecoveryCandidate cand : interpretedQuery.getTypoRecoveryCandidates()) {
                if (cand != null && cand.getRecoveredQueryPhrase() != null) {
                    alternatives.add(cand.getRecoveredQueryPhrase());
                }
            }
        }
        return alternatives;
    }

    private long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private String categoryKeyFor(SearchEntityType type) {
        return switch (type) {
            case JOB -> "jobs";
            case COMPANY -> "companies";
            case CANDIDATE -> "candidates";
            case DOCUMENT -> "documents";
            case RECRUITMENT_CONTENT -> "content";
        };
    }
}
