package com.hyrrapp.search.planning;

import com.hyrrapp.search.api.SearchFilterCriterion;
import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.interpretation.TypoRecoveryCandidate;
import com.hyrrapp.search.navigation.SearchFacetDefinition;
import com.hyrrapp.search.navigation.SearchFacetRegistry;
import com.hyrrapp.search.navigation.SearchFilterFieldDefinition;
import com.hyrrapp.search.navigation.SearchFilterFieldRegistry;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.orchestration.UniversalResultBlender;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldQueryBuilder;
import com.hyrrapp.search.retrieval.SearchableFieldCatalog;
import com.hyrrapp.search.security.SearchPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Default implementation of {@link SearchQueryPlanner} (Module 24).
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Validates mandatory security, role, and tenant isolation invariants before planning.</li>
 *   <li>Computes a deterministic {@link QueryComplexityEstimate} from measurable signals and enforces configured limits.</li>
 *   <li>Orders participating domains in canonical priority order ({@code JOB -> COMPANY -> CANDIDATE -> DOCUMENT})
 *       so execution order is deterministic and independent of client request ordering.</li>
 *   <li>Pre-filters domain-applicable structured filters and facets via {@link SearchFilterFieldRegistry}
 *       and {@link SearchFacetRegistry} to eliminate unnecessary per-domain work and unsupported aggregations.</li>
 *   <li>Bounds synonym and typo-recovery expansion clauses to {@link SearchQueryPlanningProperties#getMaxExpansionClauses()}.</li>
 *   <li>Selects the optimal {@link QueryExecutionStrategy} while preserving 100% of intended search semantics.</li>
 * </ul>
 */
@Component
public class DefaultSearchQueryPlanner implements SearchQueryPlanner {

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

    private final SearchQueryPlanningProperties planningProperties;
    private final SearchableFieldCatalog fieldCatalog;
    private final SearchFilterFieldRegistry filterFieldRegistry;
    private final SearchFacetRegistry facetRegistry;

    public DefaultSearchQueryPlanner() {
        this(
                new SearchQueryPlanningProperties(),
                new SearchableFieldCatalog(),
                new SearchFilterFieldRegistry(),
                new SearchFacetRegistry()
        );
    }

    @Autowired
    public DefaultSearchQueryPlanner(
            SearchQueryPlanningProperties planningProperties,
            SearchableFieldCatalog fieldCatalog,
            SearchFilterFieldRegistry filterFieldRegistry,
            SearchFacetRegistry facetRegistry) {
        this.planningProperties = planningProperties;
        this.fieldCatalog = fieldCatalog;
        this.filterFieldRegistry = filterFieldRegistry;
        this.facetRegistry = facetRegistry;
    }

    @Override
    public SearchExecutionPlan plan(ValidatedSearchCriteria criteria, boolean openSearchActive) {
        if (criteria == null) {
            throw new SearchRequestValidationException("request", "Validated search criteria is required for query planning");
        }

        NormalizedSearchQuery normalizedQuery = criteria.getNormalizedQuery();
        if (normalizedQuery == null || !normalizedQuery.isValidSearchable()) {
            throw new SearchRequestValidationException("query", "Search query must contain at least one searchable term");
        }

        List<SearchEntityType> requestedDomains = criteria.getEntityTypes();
        if (requestedDomains == null || requestedDomains.isEmpty()) {
            throw new SearchRequestValidationException("entityTypes", "At least one search entity type is required");
        }

        // 1. Verify mandatory security & tenant isolation invariants for restricted domains
        verifyMandatorySecurityInvariants(requestedDomains, criteria.getPrincipal(), criteria.getEffectiveTenantId());

        // 2. Order participating domains deterministically by canonical priority (JOB -> COMPANY -> CANDIDATE -> DOCUMENT)
        List<SearchEntityType> canonicalOrderedDomains = requestedDomains.stream()
                .distinct()
                .sorted(Comparator.comparingInt(UniversalResultBlender::domainPriorityFor))
                .toList();

        Set<SearchEntityType> supportedEngineDomains = openSearchActive
                ? OPENSEARCH_RETRIEVAL_DOMAINS
                : LOCAL_PROJECTION_DOMAINS;

        // 3. Bound synonym and typo-recovery expansion clauses
        InterpretedSearchQuery interpreted = criteria.getInterpretedQuery();
        int maxExpansions = planningProperties.getMaxExpansionClauses();
        List<String> boundedSynonyms = boundSynonymAlternatives(interpreted, maxExpansions);
        int remainingExpansionBudget = Math.max(0, maxExpansions - boundedSynonyms.size());
        List<TypoRecoveryCandidate> boundedTypos = boundTypoCandidates(interpreted, remainingExpansionBudget);
        List<String> boundedFallbacks = buildBoundedFallbackQueries(boundedSynonyms, boundedTypos, maxExpansions);
        int totalBoundedExpansions = boundedSynonyms.size() + boundedTypos.size();

        // 4. Build per-domain execution plans with pre-scoped filters and facets
        List<DomainExecutionPlan> domainPlans = new ArrayList<>(canonicalOrderedDomains.size());
        int executableDomainCount = 0;
        int skippedDomainCount = 0;
        int totalSearchableFields = 0;
        int totalFacetAggregationsPlanned = 0;

        int requestedPage = criteria.getPage();
        int requestedSize = criteria.getSize();
        long paginationWindowDepth = ((long) requestedPage + 1L) * (long) requestedSize;
        int candidateLimit = Math.min(
                planningProperties.getMaxCandidateWindowPerDomain(),
                Math.max((int) Math.min(paginationWindowDepth, planningProperties.getMaxCandidateWindowPerDomain()), requestedSize)
        );

        for (SearchEntityType domain : canonicalOrderedDomains) {
            boolean isSupported = supportedEngineDomains.contains(domain)
                    && (!openSearchActive || fieldCatalog.isSupportedForRetrieval(domain));

            if (!isSupported) {
                skippedDomainCount++;
                domainPlans.add(DomainExecutionPlan.builder()
                        .entityType(domain)
                        .domainPriority(UniversalResultBlender.domainPriorityFor(domain))
                        .executable(false)
                        .skipReason("Search retrieval execution is not yet available for entity type '" + domain.getCode() + "'")
                        .applicableFilters(List.of())
                        .applicableFacets(List.of())
                        .boundedSynonymAlternatives(List.of())
                        .boundedTypoCandidates(List.of())
                        .boundedFallbackQueries(List.of())
                        .candidateRetrievalLimit(0)
                        .timeoutMs(planningProperties.getPerDomainTimeoutMs())
                        .mandatoryTenantFilterRequired(requiresMandatoryTenantFilter(domain))
                        .effectiveTenantId(criteria.getEffectiveTenantId())
                        .build());
                continue;
            }

            executableDomainCount++;
            if (fieldCatalog.isSupportedForRetrieval(domain)) {
                totalSearchableFields += fieldCatalog.getSearchableFields(domain).size();
            }

            List<SearchFilterCriterion> domainFilters = selectApplicableFilters(domain, criteria);
            List<String> domainFacets = selectApplicableFacets(domain, criteria.getRequestedFacets());
            totalFacetAggregationsPlanned += domainFacets.size();

            domainPlans.add(DomainExecutionPlan.builder()
                    .entityType(domain)
                    .domainPriority(UniversalResultBlender.domainPriorityFor(domain))
                    .executable(true)
                    .applicableFilters(domainFilters)
                    .applicableFacets(domainFacets)
                    .boundedSynonymAlternatives(boundedSynonyms)
                    .boundedTypoCandidates(boundedTypos)
                    .boundedFallbackQueries(boundedFallbacks)
                    .candidateRetrievalLimit(openSearchActive ? requestedSize : planningProperties.getMaxCandidateWindowPerDomain())
                    .timeoutMs(planningProperties.getPerDomainTimeoutMs())
                    .mandatoryTenantFilterRequired(requiresMandatoryTenantFilter(domain))
                    .effectiveTenantId(criteria.getEffectiveTenantId())
                    .build());
        }

        // 5. Compute measurable complexity estimate and enforce complexity & resource limits
        QueryComplexityEstimate complexityEstimate = evaluateComplexity(
                canonicalOrderedDomains.size(),
                executableDomainCount,
                normalizedQuery.getTokenCount(),
                totalSearchableFields,
                countRequestFilters(criteria),
                criteria.getRequestedFacets() != null ? criteria.getRequestedFacets().size() : 0,
                totalBoundedExpansions,
                requestedSize,
                paginationWindowDepth
        );

        if (planningProperties.isEnabled() && !complexityEstimate.isWithinLimits()) {
            throw new SearchRequestValidationException(
                    complexityEstimate.getViolatedLimitField(),
                    complexityEstimate.getRejectionReason()
            );
        }

        // 6. Select execution strategy based on verified domain count, expansions, and facets
        QueryExecutionStrategy strategy = selectStrategy(
                canonicalOrderedDomains.size(),
                totalBoundedExpansions,
                totalFacetAggregationsPlanned
        );

        List<String> plannedDomainOrder = domainPlans.stream()
                .map(p -> p.getEntityType().getCode())
                .toList();

        SearchQueryPlanDiagnosticsDto diagnostics = SearchQueryPlanDiagnosticsDto.builder()
                .strategy(strategy.name())
                .complexityScore(complexityEstimate.getComputedComplexityScore())
                .maxComplexityScore(complexityEstimate.getMaxAllowedComplexityScore())
                .plannedDomainOrder(plannedDomainOrder)
                .eligibleDomains(canonicalOrderedDomains.size())
                .executableDomains(executableDomainCount)
                .skippedDomains(skippedDomainCount)
                .plannedFacetAggregations(totalFacetAggregationsPlanned)
                .boundedExpansionClauses(totalBoundedExpansions)
                .perDomainTimeoutMs(planningProperties.getPerDomainTimeoutMs())
                .totalOrchestrationBudgetMs(planningProperties.getTotalOrchestrationBudgetMs())
                .build();

        return SearchExecutionPlan.builder()
                .correlationId(criteria.getCorrelationId())
                .strategy(strategy)
                .validatedCriteria(criteria)
                .complexityEstimate(complexityEstimate)
                .domainPlans(List.copyOf(domainPlans))
                .eligibleDomainCount(canonicalOrderedDomains.size())
                .executableDomainCount(executableDomainCount)
                .skippedDomainCount(skippedDomainCount)
                .totalFacetAggregationsPlanned(totalFacetAggregationsPlanned)
                .boundedExpansionCount(totalBoundedExpansions)
                .perDomainTimeoutMs(planningProperties.getPerDomainTimeoutMs())
                .totalOrchestrationBudgetMs(planningProperties.getTotalOrchestrationBudgetMs())
                .diagnostics(diagnostics)
                .build();
    }

    private void verifyMandatorySecurityInvariants(
            List<SearchEntityType> domains,
            SearchPrincipal principal,
            Long effectiveTenantId) {

        for (SearchEntityType domain : domains) {
            if (domain == SearchEntityType.CANDIDATE
                    || domain == SearchEntityType.DOCUMENT
                    || domain == SearchEntityType.RECRUITMENT_CONTENT) {
                if (principal == null || !isPrivilegedRole(principal.getRole())) {
                    throw new AccessDeniedException(
                            "Access denied: searching entity type '" + domain.getCode() + "' requires privileged role"
                    );
                }
            }
            if (requiresMandatoryTenantFilter(domain) && effectiveTenantId == null) {
                throw new AccessDeniedException(
                        "Access denied: tenant context is required for tenant-isolated domain '" + domain.getCode() + "'"
                );
            }
        }
    }

    private boolean isPrivilegedRole(String role) {
        if (role == null) return false;
        String upper = role.toUpperCase();
        if (upper.startsWith("ROLE_")) {
            upper = upper.substring(5);
        }
        return "RECRUITER".equals(upper)
                || "HIRING_MANAGER".equals(upper)
                || "COMPANY_ADMIN".equals(upper)
                || "COMPANY_OWNER".equals(upper)
                || "EMPLOYER".equals(upper)
                || "ADMIN".equals(upper)
                || "SUPER_ADMIN".equals(upper)
                || "SUPERADMIN".equals(upper)
                || "INTERNAL_SERVICE".equals(upper);
    }

    private boolean requiresMandatoryTenantFilter(SearchEntityType domain) {
        return domain == SearchEntityType.DOCUMENT || domain == SearchEntityType.RECRUITMENT_CONTENT;
    }

    private List<SearchFilterCriterion> selectApplicableFilters(
            SearchEntityType domain,
            ValidatedSearchCriteria criteria) {

        List<SearchFilterCriterion> result = new ArrayList<>();
        if (criteria.getFilters() != null && !criteria.getFilters().isEmpty()) {
            for (SearchFilterCriterion c : criteria.getFilters()) {
                if (c == null || c.getField() == null) continue;
                Optional<SearchFilterFieldDefinition> defOpt = filterFieldRegistry.findByPublicField(c.getField());
                if (defOpt.isPresent() && defOpt.get().supportsEntity(domain)) {
                    result.add(c);
                }
            }
            return List.copyOf(result);
        }

        // Map legacy/normalized filter map entries if structured filters list was not used
        Map<String, Object> fallbackMap = criteria.getNormalizedFilterMap();
        if (fallbackMap != null && !fallbackMap.isEmpty()) {
            for (Map.Entry<String, Object> e : fallbackMap.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                Optional<SearchFilterFieldDefinition> defOpt = filterFieldRegistry.findByPublicField(e.getKey());
                if (defOpt.isPresent() && defOpt.get().supportsEntity(domain)) {
                    String defaultOp = (e.getValue() instanceof java.util.Collection<?>) ? "IN"
                            : ("salaryMin".equals(e.getKey()) || "experienceYears".equals(e.getKey()) ? "GTE"
                            : ("salaryMax".equals(e.getKey()) ? "LTE" : "EQ"));
                    result.add(SearchFilterCriterion.builder()
                            .field(e.getKey())
                            .operator(defaultOp)
                            .value(e.getValue())
                            .build());
                }
            }
        }
        return List.copyOf(result);
    }

    private List<String> selectApplicableFacets(SearchEntityType domain, List<String> requestedFacets) {
        if (requestedFacets == null || requestedFacets.isEmpty()) {
            return List.of();
        }
        return facetRegistry.getFacetsForEntity(domain, requestedFacets).stream()
                .map(SearchFacetDefinition::getPublicFacetKey)
                .toList();
    }

    private List<String> boundSynonymAlternatives(InterpretedSearchQuery interpreted, int maxExpansions) {
        if (interpreted == null || interpreted.getSynonymAlternatives() == null || maxExpansions <= 0) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String syn : interpreted.getSynonymAlternatives()) {
            if (syn == null || syn.isBlank()) continue;
            result.add(syn);
            if (result.size() >= maxExpansions) break;
        }
        return List.copyOf(result);
    }

    private List<TypoRecoveryCandidate> boundTypoCandidates(InterpretedSearchQuery interpreted, int maxRemaining) {
        if (interpreted == null || interpreted.getTypoRecoveryCandidates() == null || maxRemaining <= 0) {
            return List.of();
        }
        List<TypoRecoveryCandidate> result = new ArrayList<>();
        for (TypoRecoveryCandidate tc : interpreted.getTypoRecoveryCandidates()) {
            if (tc == null || tc.getRecoveredQueryPhrase() == null) continue;
            result.add(tc);
            if (result.size() >= maxRemaining) break;
        }
        return List.copyOf(result);
    }

    private List<String> buildBoundedFallbackQueries(
            List<String> boundedSynonyms,
            List<TypoRecoveryCandidate> boundedTypos,
            int maxExpansions) {

        Set<String> phrases = new LinkedHashSet<>();
        for (String syn : boundedSynonyms) {
            phrases.add(syn);
            if (phrases.size() >= maxExpansions) break;
        }
        if (phrases.size() < maxExpansions) {
            for (TypoRecoveryCandidate tc : boundedTypos) {
                phrases.add(tc.getRecoveredQueryPhrase());
                if (phrases.size() >= maxExpansions) break;
            }
        }
        return List.copyOf(phrases);
    }

    private int countRequestFilters(ValidatedSearchCriteria criteria) {
        if (criteria.getFilters() != null && !criteria.getFilters().isEmpty()) {
            return criteria.getFilters().size();
        }
        if (criteria.getNormalizedFilterMap() != null) {
            return criteria.getNormalizedFilterMap().size();
        }
        return 0;
    }

    private QueryComplexityEstimate evaluateComplexity(
            int participatingDomainCount,
            int executableDomainCount,
            int queryTokenCount,
            int totalSearchableFieldCount,
            int filterCount,
            int requestedFacetCount,
            int expansionAlternativeCount,
            int requestedPageSize,
            long paginationWindowDepth) {

        // Deterministic complexity score formula grounded in verified request dimensions:
        // - Each participating domain contributes 10 base points
        // - Each query token contributes 2 points
        // - Each expansion clause contributes 4 points per executable domain
        // - Each filter contributes 2 points
        // - Each requested facet contributes 5 points
        // - Deep pagination (> 1000 offset) contributes up to 15 points
        int deepPagePenalty = paginationWindowDepth > 1000
                ? (int) Math.min(15, paginationWindowDepth / 500)
                : 0;
        int computedScore = (participatingDomainCount * 10)
                + (queryTokenCount * 2)
                + (expansionAlternativeCount * Math.max(1, executableDomainCount) * 4)
                + (filterCount * 2)
                + (requestedFacetCount * 5)
                + deepPagePenalty;

        String violatedField = null;
        String rejectionReason = null;

        if (participatingDomainCount > planningProperties.getMaxParticipatingDomains()) {
            violatedField = "entityTypes";
            rejectionReason = "Requested domain count (" + participatingDomainCount
                    + ") exceeds maximum planned domain fan-out limit of " + planningProperties.getMaxParticipatingDomains();
        } else if (queryTokenCount > planningProperties.getMaxQueryTokens()) {
            violatedField = "query";
            rejectionReason = "Normalized query token count (" + queryTokenCount
                    + ") exceeds maximum planned token limit of " + planningProperties.getMaxQueryTokens();
        } else if (filterCount > planningProperties.getMaxFilterCriteria()) {
            violatedField = "filters";
            rejectionReason = "Requested filter count (" + filterCount
                    + ") exceeds maximum planned filter limit of " + planningProperties.getMaxFilterCriteria();
        } else if (requestedFacetCount > planningProperties.getMaxRequestedFacets()) {
            violatedField = "facets";
            rejectionReason = "Requested facet count (" + requestedFacetCount
                    + ") exceeds maximum planned facet limit of " + planningProperties.getMaxRequestedFacets();
        } else if (requestedPageSize < 1 || requestedPageSize > OpenSearchMultiFieldQueryBuilder.MAX_PAGE_SIZE) {
            violatedField = "size";
            rejectionReason = "Requested page size (" + requestedPageSize
                    + ") exceeds maximum permitted page size of " + OpenSearchMultiFieldQueryBuilder.MAX_PAGE_SIZE;
        } else if (paginationWindowDepth > OpenSearchMultiFieldQueryBuilder.MAX_RESULT_WINDOW) {
            violatedField = "page";
            rejectionReason = "Deep pagination window (" + paginationWindowDepth
                    + ") exceeds maximum supported result window of " + OpenSearchMultiFieldQueryBuilder.MAX_RESULT_WINDOW;
        } else if (computedScore > planningProperties.getMaxComplexityScore()) {
            violatedField = "queryComplexity";
            rejectionReason = "Computed query complexity score (" + computedScore
                    + ") exceeds maximum permitted complexity budget of " + planningProperties.getMaxComplexityScore();
        }

        return QueryComplexityEstimate.builder()
                .participatingDomainCount(participatingDomainCount)
                .executableDomainCount(executableDomainCount)
                .queryTokenCount(queryTokenCount)
                .totalSearchableFieldCount(totalSearchableFieldCount)
                .filterCount(filterCount)
                .requestedFacetCount(requestedFacetCount)
                .expansionAlternativeCount(expansionAlternativeCount)
                .requestedPageSize(requestedPageSize)
                .paginationWindowDepth(paginationWindowDepth)
                .computedComplexityScore(computedScore)
                .maxAllowedComplexityScore(planningProperties.getMaxComplexityScore())
                .withinLimits(violatedField == null)
                .violatedLimitField(violatedField)
                .rejectionReason(rejectionReason)
                .build();
    }

    private QueryExecutionStrategy selectStrategy(
            int domainCount,
            int boundedExpansions,
            int plannedFacetAggregations) {

        if (domainCount == 1) {
            return (boundedExpansions == 0 && plannedFacetAggregations == 0)
                    ? QueryExecutionStrategy.SINGLE_DOMAIN_FOCUSED
                    : QueryExecutionStrategy.SINGLE_DOMAIN_EXPANDED;
        }
        return (boundedExpansions == 0)
                ? QueryExecutionStrategy.MULTI_DOMAIN_SELECTIVE
                : QueryExecutionStrategy.MULTI_DOMAIN_BOUNDED_EXPANSION;
    }
}

