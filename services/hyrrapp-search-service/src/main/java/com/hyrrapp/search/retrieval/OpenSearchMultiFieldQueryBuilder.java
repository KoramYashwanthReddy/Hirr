package com.hyrrapp.search.retrieval;

import com.hyrrapp.search.api.SearchFilterCriterion;
import com.hyrrapp.search.api.SearchFilterOperator;
import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.booleanquery.BooleanSearchFieldRegistry;
import com.hyrrapp.search.booleanquery.OpenSearchBooleanQueryTranslator;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.interpretation.TypoRecoveryCandidate;
import com.hyrrapp.search.navigation.SearchFacetDefinition;
import com.hyrrapp.search.navigation.SearchFacetRegistry;
import com.hyrrapp.search.navigation.SearchFilterFieldDefinition;
import com.hyrrapp.search.navigation.SearchFilterFieldRegistry;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.navigation.SearchSortRegistry;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.planning.DomainExecutionPlan;
import com.hyrrapp.search.security.DefaultSearchAuthorizationService;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import org.opensearch.client.json.JsonData;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.SortOptions;
import org.opensearch.client.opensearch._types.SortOrder;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.opensearch.client.opensearch._types.query_dsl.BoolQuery;
import org.opensearch.client.opensearch._types.query_dsl.Operator;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.TextQueryType;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Constructs safe, parameterized OpenSearch {@link SearchRequest} objects using the official OpenSearch Java client API (Modules 20, 21 & 22).
 *
 * <p>Guarantees:
 * <ul>
 *   <li>User query input is treated strictly as data (never raw DSL).</li>
 *   <li>Blank or unsearchable normalized queries are rejected and never trigger {@code match_all}.</li>
 *   <li>Index target is resolved exclusively via {@link SearchIndexAliasResolver}.</li>
 *   <li>Searchable fields and {@code _source} projections come exclusively from {@link SearchableFieldCatalog}.</li>
 *   <li>Mandatory visibility, lifecycle eligibility, and server-side tenant isolation filters are enforced across all original, synonym, typo-recovery, sort, and facet aggregation clauses.</li>
 *   <li>Deterministic sorting always includes {@code id ASC} as a tie-breaker.</li>
 * </ul>
 */
@Component
public class OpenSearchMultiFieldQueryBuilder {

    public static final int MAX_PAGE_SIZE = 50;
    public static final int MAX_RESULT_WINDOW = 10_000;
    public static final float SYNONYM_ALTERNATIVE_BOOST = 0.75f;
    public static final float TYPO_RECOVERY_BOOST = 0.60f;

    private static final Set<String> TEXT_MATCH_FILTER_FIELDS = Set.of("location", "department", "company");

    private final SearchIndexAliasResolver aliasResolver;
    private final SearchableFieldCatalog fieldCatalog;
    private final OpenSearchProperties openSearchProperties;
    private final SearchSortRegistry sortRegistry;
    private final SearchFilterFieldRegistry filterFieldRegistry;
    private final SearchFacetRegistry facetRegistry;
    private final SearchAuthorizationService authorizationService;
    private final OpenSearchBooleanQueryTranslator booleanQueryTranslator;

    public OpenSearchMultiFieldQueryBuilder(
            SearchIndexAliasResolver aliasResolver,
            SearchableFieldCatalog fieldCatalog,
            OpenSearchProperties openSearchProperties) {
        this(
                aliasResolver,
                fieldCatalog,
                openSearchProperties,
                new SearchSortRegistry(),
                new SearchFilterFieldRegistry(),
                new SearchFacetRegistry(),
                new DefaultSearchAuthorizationService(),
                new OpenSearchBooleanQueryTranslator(fieldCatalog, new BooleanSearchFieldRegistry())
        );
    }

    public OpenSearchMultiFieldQueryBuilder(
            SearchIndexAliasResolver aliasResolver,
            SearchableFieldCatalog fieldCatalog,
            OpenSearchProperties openSearchProperties,
            SearchSortRegistry sortRegistry,
            SearchFilterFieldRegistry filterFieldRegistry,
            SearchFacetRegistry facetRegistry) {
        this(
                aliasResolver,
                fieldCatalog,
                openSearchProperties,
                sortRegistry,
                filterFieldRegistry,
                facetRegistry,
                new DefaultSearchAuthorizationService(),
                new OpenSearchBooleanQueryTranslator(fieldCatalog, new BooleanSearchFieldRegistry())
        );
    }

    public OpenSearchMultiFieldQueryBuilder(
            SearchIndexAliasResolver aliasResolver,
            SearchableFieldCatalog fieldCatalog,
            OpenSearchProperties openSearchProperties,
            SearchSortRegistry sortRegistry,
            SearchFilterFieldRegistry filterFieldRegistry,
            SearchFacetRegistry facetRegistry,
            SearchAuthorizationService authorizationService) {
        this(
                aliasResolver,
                fieldCatalog,
                openSearchProperties,
                sortRegistry,
                filterFieldRegistry,
                facetRegistry,
                authorizationService,
                new OpenSearchBooleanQueryTranslator(fieldCatalog, new BooleanSearchFieldRegistry())
        );
    }

    @Autowired
    public OpenSearchMultiFieldQueryBuilder(
            SearchIndexAliasResolver aliasResolver,
            SearchableFieldCatalog fieldCatalog,
            OpenSearchProperties openSearchProperties,
            SearchSortRegistry sortRegistry,
            SearchFilterFieldRegistry filterFieldRegistry,
            SearchFacetRegistry facetRegistry,
            SearchAuthorizationService authorizationService,
            OpenSearchBooleanQueryTranslator booleanQueryTranslator) {
        this.aliasResolver = aliasResolver;
        this.fieldCatalog = fieldCatalog;
        this.openSearchProperties = openSearchProperties;
        this.sortRegistry = sortRegistry;
        this.filterFieldRegistry = filterFieldRegistry;
        this.facetRegistry = facetRegistry;
        this.authorizationService = authorizationService != null ? authorizationService : new DefaultSearchAuthorizationService();
        this.booleanQueryTranslator = booleanQueryTranslator != null ? booleanQueryTranslator : new OpenSearchBooleanQueryTranslator(fieldCatalog, new BooleanSearchFieldRegistry());
    }

    /**
     * Builds a bounded, tenant-safe OpenSearch {@link SearchRequest} for the specified entity type and validated criteria.
     */
    public SearchRequest buildSearchRequest(SearchEntityType entityType, ValidatedSearchCriteria criteria) {
        return buildSearchRequest(entityType, criteria, criteria != null ? criteria.getActiveDomainPlan() : null);
    }

    /**
     * Builds a bounded, tenant-safe OpenSearch {@link SearchRequest} using pre-planned {@link DomainExecutionPlan}
     * constraints when supplied (Module 24).
     */
    public SearchRequest buildSearchRequest(
            SearchEntityType entityType,
            ValidatedSearchCriteria criteria,
            DomainExecutionPlan domainPlan) {

        if (criteria == null) {
            throw new SearchRequestValidationException("request", "Validated search criteria must not be null");
        }

        NormalizedSearchQuery normalizedQuery = criteria.getNormalizedQuery();
        if (normalizedQuery == null || !normalizedQuery.isValidSearchable()) {
            throw new SearchRequestValidationException("query", "Search query must contain at least one searchable term");
        }

        // 1. Validate pagination bounds and deep-pagination window before building OpenSearch request
        int size = criteria.getSize();
        int page = criteria.getPage();
        if (page < 0) {
            throw new SearchRequestValidationException("page", "Page index must not be negative");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new SearchRequestValidationException("size", "Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        long endOffset = ((long) page + 1L) * (long) size;
        if (endOffset > MAX_RESULT_WINDOW) {
            throw new SearchRequestValidationException("page",
                    "Deep pagination window exceeded: (page + 1) * size (" + endOffset
                            + ") exceeds maximum supported result window of " + MAX_RESULT_WINDOW);
        }
        int from = page * size;

        // 2. Resolve canonical read alias (reuse pre-resolved alias from DomainExecutionPlan when available)
        String readAlias = (domainPlan != null && domainPlan.getResolvedReadAlias() != null && !domainPlan.getResolvedReadAlias().isBlank())
                ? domainPlan.getResolvedReadAlias()
                : aliasResolver.resolveReadAlias(entityType);

        // 3. Enforce domain role and server-side tenant isolation constraints
        enforceDomainAndTenantSecurity(entityType, criteria);

        // 4. Resolve and validate deterministic sort options for the target entity type
        List<SortOptions> sortOptions = buildDeterministicSortOptions(entityType, criteria);

        // 5. Build multi-field text + normalized keyword + bounded synonym/typo-recovery query (or Boolean AST translation, Module 61)
        Query lexicalMatchQuery;
        if (criteria.getBooleanExpression() != null) {
            lexicalMatchQuery = booleanQueryTranslator.translate(entityType, criteria.getBooleanExpression());
        } else {
            lexicalMatchQuery = buildMultiFieldLexicalQuery(entityType, normalizedQuery, criteria.getInterpretedQuery(), domainPlan);
        }

        // 6. Build mandatory visibility, eligibility, tenant, and validated user filter clauses
        List<Query> filterClauses = buildFilterClauses(entityType, criteria, domainPlan);
        List<Query> mustNotClauses = List.of(
                Query.of(q -> q.term(t -> t.field("visibility").value(FieldValue.of("DELETED"))))
        );

        Query rootBoolQuery = Query.of(q -> q.bool(b -> {
            b.must(lexicalMatchQuery);
            b.filter(filterClauses);
            b.mustNot(mustNotClauses);
            return b;
        }));

        // 7. Build bounded, tenant-safe facet aggregations for approved requested facets
        List<String> facetsToBuild = domainPlan != null
                ? domainPlan.getApplicableFacets()
                : criteria.getRequestedFacets();
        Map<String, Aggregation> aggregations = buildFacetAggregations(entityType, facetsToBuild);

        int plannedTimeout = (domainPlan != null && domainPlan.getTimeoutMs() > 0)
                ? Math.min(domainPlan.getTimeoutMs(), Math.max(500, openSearchProperties.getSocketTimeoutMs()))
                : Math.max(500, openSearchProperties.getSocketTimeoutMs());
        List<String> sourceIncludes = fieldCatalog.getSourceIncludes(entityType);

        return SearchRequest.of(req -> {
            req.index(readAlias)
                    .query(rootBoolQuery)
                    .from(from)
                    .size(size)
                    .sort(sortOptions)
                    .trackTotalHits(t -> t.count(MAX_RESULT_WINDOW))
                    .timeout(plannedTimeout + "ms")
                    .source(src -> src.filter(f -> f.includes(sourceIncludes)));
            if (!aggregations.isEmpty()) {
                req.aggregations(aggregations);
            }
            return req;
        });
    }

    private List<SortOptions> buildDeterministicSortOptions(SearchEntityType entityType, ValidatedSearchCriteria criteria) {
        SearchSortOption sortOpt = criteria.getSortOption();
        if (sortOpt == null) {
            String rawSort = criteria.getSort() != null ? criteria.getSort() : "relevance";
            sortOpt = sortRegistry.resolve(rawSort).orElseThrow(() ->
                    new SearchRequestValidationException("sort", "Unsupported sort parameter: '" + rawSort + "'"));
        }

        if (!sortOpt.supportsEntity(entityType)) {
            throw new SearchRequestValidationException("sort",
                    "Sort option '" + sortOpt.getCanonicalKey() + "' is not supported for entity type '" + entityType.getCode() + "'");
        }

        SortOrder primaryOrder = "ASC".equalsIgnoreCase(sortOpt.getDirection()) ? SortOrder.Asc : SortOrder.Desc;
        List<SortOptions> sorts = new ArrayList<>(2);

        if (sortOpt.isRelevanceSort()) {
            sorts.add(SortOptions.of(s -> s.score(sc -> sc.order(primaryOrder))));
        } else {
            String fieldPath = sortOpt.getOpenSearchFieldPath();
            String missingPolicy = sortOpt.getMissingPolicy();
            sorts.add(SortOptions.of(s -> s.field(f -> f
                    .field(fieldPath)
                    .order(primaryOrder)
                    .missing(FieldValue.of(missingPolicy))
            )));
        }

        // Mandatory deterministic tie-breaker: id ASC
        String tieField = sortOpt.getTieBreakerField();
        SortOrder tieOrder = "DESC".equalsIgnoreCase(sortOpt.getTieBreakerDirection()) ? SortOrder.Desc : SortOrder.Asc;
        sorts.add(SortOptions.of(s -> s.field(f -> f
                .field(tieField)
                .order(tieOrder)
        )));

        return sorts;
    }

    private Map<String, Aggregation> buildFacetAggregations(
            SearchEntityType entityType,
            List<String> requestedFacets) {

        if (requestedFacets == null || requestedFacets.isEmpty()) {
            return Map.of();
        }

        List<SearchFacetDefinition> defs = facetRegistry.getFacetsForEntity(entityType, requestedFacets);
        if (defs.isEmpty()) {
            return Map.of();
        }

        Map<String, Aggregation> aggs = new LinkedHashMap<>();
        for (SearchFacetDefinition def : defs) {
            int maxBuckets = Math.min(Math.max(1, def.getMaxBuckets()), SearchFacetRegistry.MAX_BUCKETS_PER_FACET);
            String osField = def.getOpenSearchFieldPath();
            aggs.put(def.getPublicFacetKey(), Aggregation.of(a -> a.terms(t -> t
                    .field(osField)
                    .size(maxBuckets)
            )));
        }
        return aggs;
    }

    private Query buildMultiFieldLexicalQuery(
            SearchEntityType entityType,
            NormalizedSearchQuery normalizedQuery,
            InterpretedSearchQuery interpretedQuery,
            DomainExecutionPlan domainPlan) {

        List<String> analyzedBoostedFields = fieldCatalog.getBoostedAnalyzedFieldExpressions(entityType);

        List<SearchFieldDefinition> keywordAndRawFields = fieldCatalog.getKeywordAndRawFields(entityType);
        String matchingQuery = normalizedQuery.getNormalizedMatchingQuery();
        String asciiFoldedQuery = normalizedQuery.getAsciiFoldedQuery();
        List<FieldValue> tokenValues = normalizedQuery.getTokens().stream()
                .map(FieldValue::of)
                .toList();

        List<Query> shouldClauses = new ArrayList<>();

        // Clause A: Multi-match across approved analyzed text fields (original normalized query at 1.0x boost)
        shouldClauses.add(Query.of(q -> q.multiMatch(mm -> mm
                .query(matchingQuery)
                .fields(analyzedBoostedFields)
                .type(TextQueryType.BestFields)
                .operator(Operator.Or)
        )));

        // Clause B: Multi-match on ASCII-folded query when Latin diacritics were folded
        if (!asciiFoldedQuery.equals(matchingQuery)) {
            shouldClauses.add(Query.of(q -> q.multiMatch(mm -> mm
                    .query(asciiFoldedQuery)
                    .fields(analyzedBoostedFields)
                    .type(TextQueryType.BestFields)
                    .operator(Operator.Or)
            )));
        }

        // Clause C: Normalized keyword and .raw subfield matching (preserves C++, C#, .NET, exact titles/skills)
        for (SearchFieldDefinition kwField : keywordAndRawFields) {
            if (kwField.getMappingKind() == SearchFieldDefinition.FieldMappingKind.NORMALIZED_KEYWORD) {
                shouldClauses.add(Query.of(q -> q.terms(t -> t
                        .field(kwField.getOpenSearchFieldPath())
                        .terms(tv -> tv.value(tokenValues))
                        .boost(kwField.getBoost())
                )));
            } else if (kwField.getMappingKind() == SearchFieldDefinition.FieldMappingKind.RAW_SUBFIELD) {
                shouldClauses.add(Query.of(q -> q.term(t -> t
                        .field(kwField.getOpenSearchFieldPath())
                        .value(FieldValue.of(asciiFoldedQuery))
                        .boost(kwField.getBoost())
                )));
            }
        }

        // Clause D: Governed Synonym Alternatives (Module 21 & 24, bounded by DomainExecutionPlan)
        List<String> synonymAlternatives = domainPlan != null
                ? domainPlan.getBoundedSynonymAlternatives()
                : (interpretedQuery != null && interpretedQuery.getSynonymAlternatives() != null
                        ? interpretedQuery.getSynonymAlternatives() : List.of());

        if (!synonymAlternatives.isEmpty()) {
            for (String synAlt : synonymAlternatives) {
                if (synAlt == null || synAlt.isBlank()) {
                    continue;
                }
                shouldClauses.add(Query.of(q -> q.multiMatch(mm -> mm
                        .query(synAlt)
                        .fields(analyzedBoostedFields)
                        .type(TextQueryType.BestFields)
                        .operator(Operator.Or)
                        .boost(SYNONYM_ALTERNATIVE_BOOST)
                )));
                for (SearchFieldDefinition kwField : keywordAndRawFields) {
                    if (kwField.getMappingKind() == SearchFieldDefinition.FieldMappingKind.NORMALIZED_KEYWORD) {
                        shouldClauses.add(Query.of(q -> q.term(t -> t
                                .field(kwField.getOpenSearchFieldPath())
                                .value(FieldValue.of(synAlt))
                                .boost(kwField.getBoost() * SYNONYM_ALTERNATIVE_BOOST)
                        )));
                    }
                }
            }
        }

        // Clause E: Controlled Typographical Recovery Candidates (Module 21 & 24, bounded by DomainExecutionPlan)
        List<TypoRecoveryCandidate> typoCandidates = domainPlan != null
                ? domainPlan.getBoundedTypoCandidates()
                : (interpretedQuery != null && interpretedQuery.getTypoRecoveryCandidates() != null
                        ? interpretedQuery.getTypoRecoveryCandidates() : List.of());

        if (!typoCandidates.isEmpty()) {
            for (TypoRecoveryCandidate typoCandidate : typoCandidates) {
                if (typoCandidate == null || typoCandidate.getRecoveredQueryPhrase() == null) {
                    continue;
                }
                shouldClauses.add(Query.of(q -> q.multiMatch(mm -> mm
                        .query(typoCandidate.getRecoveredQueryPhrase())
                        .fields(analyzedBoostedFields)
                        .type(TextQueryType.BestFields)
                        .operator(Operator.Or)
                        .boost(TYPO_RECOVERY_BOOST)
                )));
                for (SearchFieldDefinition kwField : keywordAndRawFields) {
                    if (kwField.getMappingKind() == SearchFieldDefinition.FieldMappingKind.NORMALIZED_KEYWORD) {
                        shouldClauses.add(Query.of(q -> q.term(t -> t
                                .field(kwField.getOpenSearchFieldPath())
                                .value(FieldValue.of(typoCandidate.getRecoveredTerm()))
                                .boost(kwField.getBoost() * TYPO_RECOVERY_BOOST)
                        )));
                    }
                }
            }
        }

        return Query.of(q -> q.bool(BoolQuery.of(b -> b
                .should(shouldClauses)
                .minimumShouldMatch("1")
        )));
    }

    private List<Query> buildFilterClauses(
            SearchEntityType entityType,
            ValidatedSearchCriteria criteria,
            DomainExecutionPlan domainPlan) {

        List<Query> filters = new ArrayList<>();

        // 1. Mandatory canonical entityType discriminator filter
        filters.add(termFilter("entityType", entityType.name()));

        // 2. Mandatory visibility, lifecycle eligibility, and server-side tenant isolation filters
        switch (entityType) {
            case JOB, COMPANY -> {
                filters.add(termFilter("visibility", "PUBLIC"));
                filters.add(termFilter("attributes.status", "active"));
            }
            case CANDIDATE -> {
                filters.add(termFilter("visibility", "PUBLIC"));
                filters.add(Query.of(q -> q.term(t -> t.field("attributes.searchable").value(FieldValue.of(true)))));
                filters.add(Query.of(q -> q.term(t -> t.field("attributes.publicProfile").value(FieldValue.of(true)))));
            }
            case DOCUMENT -> {
                Long effectiveTenantId = domainPlan != null && domainPlan.getEffectiveTenantId() != null
                        ? domainPlan.getEffectiveTenantId()
                        : criteria.getEffectiveTenantId();
                if (effectiveTenantId != null) {
                    filters.add(termFilter("companyId", String.valueOf(effectiveTenantId)));
                }
                filters.add(Query.of(q -> q.term(t -> t.field("attributes.isActive").value(FieldValue.of(true)))));
                filters.add(Query.of(q -> q.terms(t -> t
                        .field("visibility")
                        .terms(tv -> tv.value(List.of(FieldValue.of("PUBLIC"), FieldValue.of("COMPANY_INTERNAL"))))
                )));
            }
            default -> throw new IllegalArgumentException("Unsupported entity type for OpenSearch query construction: " + entityType);
        }

        // 3. Apply validated structured user filters (pre-scoped by DomainExecutionPlan when supplied)
        List<SearchFilterCriterion> structuredFilters = domainPlan != null
                ? domainPlan.getApplicableFilters()
                : criteria.getFilters();

        if (structuredFilters != null && !structuredFilters.isEmpty()) {
            for (SearchFilterCriterion criterion : structuredFilters) {
                if (criterion == null || criterion.getField() == null) {
                    continue;
                }
                Optional<SearchFilterFieldDefinition> defOpt = filterFieldRegistry.findByPublicField(criterion.getField());
                if (defOpt.isEmpty() || !defOpt.get().supportsEntity(entityType)) {
                    continue;
                }
                SearchFilterFieldDefinition def = defOpt.get();
                SearchFilterOperator op = SearchFilterOperator.fromString(criterion.getOperator());
                Query filterQuery = buildSingleFilterQuery(def, op, criterion.getValue());
                if (filterQuery != null) {
                    filters.add(filterQuery);
                }
            }
        } else if (domainPlan == null && criteria.getNormalizedFilterMap() != null && !criteria.getNormalizedFilterMap().isEmpty()) {
            // Backward compatibility when callers construct ValidatedSearchCriteria directly with normalizedFilterMap
            for (Map.Entry<String, Object> entry : criteria.getNormalizedFilterMap().entrySet()) {
                Optional<SearchFilterFieldDefinition> defOpt = filterFieldRegistry.findByPublicField(entry.getKey());
                if (defOpt.isEmpty() || !defOpt.get().supportsEntity(entityType) || entry.getValue() == null) {
                    continue;
                }
                SearchFilterFieldDefinition def = defOpt.get();
                SearchFilterOperator defaultOp = resolveDefaultOperator(def, entry.getValue());
                Query filterQuery = buildSingleFilterQuery(def, defaultOp, entry.getValue());
                if (filterQuery != null) {
                    filters.add(filterQuery);
                }
            }
        }

        return filters;
    }

    private SearchFilterOperator resolveDefaultOperator(SearchFilterFieldDefinition def, Object val) {
        if (val instanceof Collection<?>) {
            return SearchFilterOperator.IN;
        }
        if ("salaryMin".equals(def.getPublicField()) || "experienceYears".equals(def.getPublicField())) {
            return SearchFilterOperator.GTE;
        }
        if ("salaryMax".equals(def.getPublicField())) {
            return SearchFilterOperator.LTE;
        }
        return SearchFilterOperator.EQ;
    }

    private Query buildSingleFilterQuery(
            SearchFilterFieldDefinition def,
            SearchFilterOperator op,
            Object rawVal) {

        if (rawVal == null) {
            return null;
        }

        String publicField = def.getPublicField();
        String osField = def.getOpenSearchFieldPath();

        // Text-analyzed location/department/company fields use match / bool-should match
        if (TEXT_MATCH_FILTER_FIELDS.contains(publicField)) {
            if (op == SearchFilterOperator.IN && rawVal instanceof Collection<?> col) {
                List<Query> matchShoulds = col.stream()
                        .map(item -> String.valueOf(item).trim())
                        .filter(s -> !s.isEmpty())
                        .map(text -> Query.of(q -> q.match(m -> m.field(osField).query(FieldValue.of(text)))))
                        .toList();
                if (matchShoulds.isEmpty()) {
                    return null;
                }
                return Query.of(q -> q.bool(b -> b.should(matchShoulds).minimumShouldMatch("1")));
            }
            String text = String.valueOf(rawVal).trim();
            if (text.isEmpty()) {
                return null;
            }
            return Query.of(q -> q.match(m -> m.field(osField).query(FieldValue.of(text))));
        }

        return switch (def.getValueType()) {
            case BOOLEAN -> {
                boolean boolVal = (rawVal instanceof Boolean b) ? b : Boolean.parseBoolean(String.valueOf(rawVal));
                yield Query.of(q -> q.term(t -> t.field(osField).value(FieldValue.of(boolVal))));
            }
            case INTEGER -> {
                int numVal = (rawVal instanceof Number n) ? n.intValue() : Integer.parseInt(String.valueOf(rawVal));
                yield switch (op) {
                    case EQ -> Query.of(q -> q.term(t -> t.field(osField).value(FieldValue.of(numVal))));
                    case GTE -> Query.of(q -> q.range(r -> r.field(osField).gte(JsonData.of(numVal))));
                    case LTE -> Query.of(q -> q.range(r -> r.field(osField).lte(JsonData.of(numVal))));
                    default -> throw new SearchRequestValidationException("filters." + publicField,
                            "Unsupported operator " + op + " for numeric filter " + publicField);
                };
            }
            case LONG_ID -> {
                if ("companyId".equals(publicField)) {
                    // companyId is mapped as keyword in OpenSearch
                    if (op == SearchFilterOperator.IN && rawVal instanceof Collection<?> col) {
                        List<FieldValue> fvs = col.stream()
                                .map(item -> FieldValue.of(String.valueOf(((Number) item).longValue())))
                                .toList();
                        yield Query.of(q -> q.terms(t -> t.field(osField).terms(tv -> tv.value(fvs))));
                    }
                    long idVal = (rawVal instanceof Number n) ? n.longValue() : Long.parseLong(String.valueOf(rawVal));
                    yield termFilter(osField, String.valueOf(idVal));
                }
                if (op == SearchFilterOperator.IN && rawVal instanceof Collection<?> col) {
                    List<FieldValue> fvs = col.stream()
                            .map(item -> FieldValue.of(((Number) item).longValue()))
                            .toList();
                    yield Query.of(q -> q.terms(t -> t.field(osField).terms(tv -> tv.value(fvs))));
                }
                long longVal = (rawVal instanceof Number n) ? n.longValue() : Long.parseLong(String.valueOf(rawVal));
                yield Query.of(q -> q.term(t -> t.field(osField).value(FieldValue.of(longVal))));
            }
            case KEYWORD_ENUM, STRING -> {
                if (op == SearchFilterOperator.IN && rawVal instanceof Collection<?> col) {
                    List<FieldValue> fvs = col.stream()
                            .map(item -> formatKeywordValue(def, item))
                            .filter(s -> !s.isEmpty())
                            .map(FieldValue::of)
                            .toList();
                    if (fvs.isEmpty()) {
                        yield null;
                    }
                    yield Query.of(q -> q.terms(t -> t.field(osField).terms(tv -> tv.value(fvs))));
                }
                String formatted = formatKeywordValue(def, rawVal);
                if (formatted.isEmpty()) {
                    yield null;
                }
                yield termFilter(osField, formatted);
            }
        };
    }

    private String formatKeywordValue(SearchFilterFieldDefinition def, Object rawVal) {
        String str = String.valueOf(rawVal).trim();
        return def.isLowercaseKeywordInOpenSearch() ? str.toLowerCase(Locale.ROOT) : str;
    }

    private void enforceDomainAndTenantSecurity(SearchEntityType entityType, ValidatedSearchCriteria criteria) {
        SearchPrincipal principal = criteria.getPrincipal();
        if (entityType == SearchEntityType.CANDIDATE || entityType == SearchEntityType.DOCUMENT) {
            if (!hasRecruiterOrAdminRole(principal)) {
                throw new AccessDeniedException("Access denied: insufficient role permissions for entity type " + entityType.getCode());
            }
        }

        if (entityType == SearchEntityType.DOCUMENT) {
            Long effectiveTenantId = criteria.getEffectiveTenantId();
            if (effectiveTenantId == null && !isPlatformAdmin(principal)) {
                throw new AccessDeniedException("Access denied: trusted server-side tenant context (companyId) is required to search documents");
            }
        }
    }

    private Query termFilter(String field, String value) {
        return Query.of(q -> q.term(t -> t.field(field).value(FieldValue.of(value))));
    }

    private boolean hasRecruiterOrAdminRole(SearchPrincipal principal) {
        return authorizationService.isRecruiterOrAdmin(principal);
    }

    private boolean isPlatformAdmin(SearchPrincipal principal) {
        return authorizationService.isPlatformAdmin(principal);
    }
}
