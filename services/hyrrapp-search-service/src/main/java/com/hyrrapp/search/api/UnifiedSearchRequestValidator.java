package com.hyrrapp.search.api;

import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.search.booleanquery.BooleanQueryValidationException;
import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.interpretation.DefaultSearchQueryInterpreter;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.interpretation.SearchQueryInterpreter;
import com.hyrrapp.search.navigation.SearchFacetDefinition;
import com.hyrrapp.search.navigation.SearchFacetRegistry;
import com.hyrrapp.search.navigation.SearchFilterFieldDefinition;
import com.hyrrapp.search.navigation.SearchFilterFieldDefinition.FilterValueType;
import com.hyrrapp.search.navigation.SearchFilterFieldRegistry;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.navigation.SearchSortRegistry;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.normalization.SearchQueryNormalizer;
import com.hyrrapp.search.security.DefaultSearchAuthorizationService;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Server-side request validator for the HUSP Unified Search API (Modules 18, 19, 21 & 22).
 * Enforces query bounds, Unicode & lexical normalization, governed query interpretation,
 * canonical entity registry allowlists, server-side filter/operator/value allowlists,
 * entity-scoped sort allowlists, facet allowlists, deep-pagination window limits,
 * DSL injection prevention, and trusted server-side tenant boundaries.
 */
@Slf4j
@Component
public class UnifiedSearchRequestValidator {

    public static final int MAX_QUERY_LENGTH = 200;
    public static final int MAX_ENTITY_TYPES = 5;
    public static final int MAX_FILTERS = 15;
    public static final int MAX_IN_VALUES = 20;
    public static final int MAX_FACETS = 10;
    public static final int MAX_PAGE_INDEX = 500;
    public static final int MIN_PAGE_SIZE = 1;
    public static final int MAX_PAGE_SIZE = 50;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_RESULT_WINDOW = 10_000;

    private static final Set<String> PROHIBITED_DSL_TOKENS = Set.of(
            "_index", "_script", "_source", "_routing", "match_all", "query_string", "function_score"
    );

    private final SearchEntityRegistry entityRegistry;
    private final SearchQueryNormalizer queryNormalizer;
    private final SearchQueryInterpreter queryInterpreter;
    private final SearchSortRegistry sortRegistry;
    private final SearchFilterFieldRegistry filterFieldRegistry;
    private final SearchFacetRegistry facetRegistry;
    private final SearchAuthorizationService authorizationService;
    private final BooleanSearchService booleanSearchService;
    private final com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageSearchService naturalLanguageSearchService;

    public UnifiedSearchRequestValidator(SearchEntityRegistry entityRegistry) {
        this(
                entityRegistry,
                new DefaultSearchQueryNormalizer(),
                new DefaultSearchQueryInterpreter(),
                new SearchSortRegistry(),
                new SearchFilterFieldRegistry(),
                new SearchFacetRegistry(),
                new DefaultSearchAuthorizationService(),
                new BooleanSearchService(),
                new com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageSearchService()
        );
    }

    public UnifiedSearchRequestValidator(SearchEntityRegistry entityRegistry, SearchQueryNormalizer queryNormalizer) {
        this(
                entityRegistry,
                queryNormalizer,
                new DefaultSearchQueryInterpreter(),
                new SearchSortRegistry(),
                new SearchFilterFieldRegistry(),
                new SearchFacetRegistry(),
                new DefaultSearchAuthorizationService(),
                new BooleanSearchService()
        );
    }

    public UnifiedSearchRequestValidator(
            SearchEntityRegistry entityRegistry,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter) {
        this(
                entityRegistry,
                queryNormalizer,
                queryInterpreter,
                new SearchSortRegistry(),
                new SearchFilterFieldRegistry(),
                new SearchFacetRegistry(),
                new DefaultSearchAuthorizationService(),
                new BooleanSearchService()
        );
    }

    public UnifiedSearchRequestValidator(
            SearchEntityRegistry entityRegistry,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            SearchSortRegistry sortRegistry,
            SearchFilterFieldRegistry filterFieldRegistry,
            SearchFacetRegistry facetRegistry) {
        this(
                entityRegistry,
                queryNormalizer,
                queryInterpreter,
                sortRegistry,
                filterFieldRegistry,
                facetRegistry,
                new DefaultSearchAuthorizationService(),
                new BooleanSearchService()
        );
    }

    public UnifiedSearchRequestValidator(
            SearchEntityRegistry entityRegistry,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            SearchSortRegistry sortRegistry,
            SearchFilterFieldRegistry filterFieldRegistry,
            SearchFacetRegistry facetRegistry,
            SearchAuthorizationService authorizationService) {
        this(
                entityRegistry,
                queryNormalizer,
                queryInterpreter,
                sortRegistry,
                filterFieldRegistry,
                facetRegistry,
                authorizationService,
                new BooleanSearchService()
        );
    }

    public UnifiedSearchRequestValidator(
            SearchEntityRegistry entityRegistry,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            SearchSortRegistry sortRegistry,
            SearchFilterFieldRegistry filterFieldRegistry,
            SearchFacetRegistry facetRegistry,
            SearchAuthorizationService authorizationService,
            BooleanSearchService booleanSearchService) {
        this(
                entityRegistry,
                queryNormalizer,
                queryInterpreter,
                sortRegistry,
                filterFieldRegistry,
                facetRegistry,
                authorizationService,
                booleanSearchService,
                new com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageSearchService()
        );
    }

    @Autowired
    public UnifiedSearchRequestValidator(
            SearchEntityRegistry entityRegistry,
            SearchQueryNormalizer queryNormalizer,
            SearchQueryInterpreter queryInterpreter,
            SearchSortRegistry sortRegistry,
            SearchFilterFieldRegistry filterFieldRegistry,
            SearchFacetRegistry facetRegistry,
            SearchAuthorizationService authorizationService,
            BooleanSearchService booleanSearchService,
            @Autowired(required = false) com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageSearchService naturalLanguageSearchService) {
        this.entityRegistry = entityRegistry;
        this.queryNormalizer = queryNormalizer;
        this.queryInterpreter = queryInterpreter;
        this.sortRegistry = sortRegistry;
        this.filterFieldRegistry = filterFieldRegistry;
        this.facetRegistry = facetRegistry;
        this.authorizationService = authorizationService != null ? authorizationService : new DefaultSearchAuthorizationService();
        this.booleanSearchService = booleanSearchService != null ? booleanSearchService : new BooleanSearchService();
        this.naturalLanguageSearchService = naturalLanguageSearchService != null ? naturalLanguageSearchService : new com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageSearchService();
    }

    /**
     * Validates an incoming UnifiedSearchRequest and produces an immutable ValidatedSearchCriteria.
     */
    public ValidatedSearchCriteria validate(UnifiedSearchRequest request, SearchPrincipal principal) {
        if (request == null) {
            throw new SearchRequestValidationException("request", "Search request body is required");
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();

        // 1. Reject unrecognized top-level JSON fields (prevents raw OpenSearch DSL injection)
        if (request.getUnknownFields() != null && !request.getUnknownFields().isEmpty()) {
            fieldErrors.put("request", "Unrecognized or prohibited request fields: "
                    + String.join(", ", request.getUnknownFields().keySet()));
        }

        // 1b. Validate API contract version (Module 53)
        if (request.getApiVersion() != null && !request.getApiVersion().isBlank()) {
            if (!"v1".equalsIgnoreCase(request.getApiVersion().trim())) {
                fieldErrors.put("apiVersion", "Unsupported API version '" + request.getApiVersion() + "'. Supported versions: ['v1']");
            }
        }

        // 2. Validate and normalize search query (Modules 18 & 19)
        NormalizedSearchQuery normalizedQuery = validateAndNormalizeQuery(request.getQuery(), fieldErrors);
        String sanitizedQuery = normalizedQuery.getCanonicalDisplayQuery();

        // 3. Validate requested entity types against SearchEntityRegistry
        List<SearchEntityType> validatedEntities = validateEntityTypes(request.getEntityTypes(), fieldErrors);

        // 4. Validate pagination and deep-pagination window limits (Module 22)
        int validPage = validatePage(request.getPage(), fieldErrors);
        int validSize = validateSize(request.getSize(), fieldErrors);
        validatePaginationWindow(validPage, validSize, fieldErrors);

        // 5. Validate sort option against server-controlled SearchSortRegistry and requested entities (Module 22)
        SearchSortOption validSortOption = validateSort(request.getSort(), validatedEntities, fieldErrors);

        // 6. Validate filter criteria against server-side SearchFilterFieldRegistry (Module 22)
        Map<String, Object> normalizedFilterMap = new LinkedHashMap<>();
        List<SearchFilterCriterion> validatedFilters = validateFilters(
                request.getFilters(), validatedEntities, normalizedFilterMap, fieldErrors
        );

        // 7. Validate requested facets against server-side SearchFacetRegistry (Module 22)
        List<String> validatedFacets = validateFacets(request.getFacets(), validatedEntities, fieldErrors);

        // 7b. Validate and parse Boolean query expression if Boolean syntax is detected (Module 61)
        BooleanExpressionNode booleanExpression = null;
        if (booleanSearchService != null && booleanSearchService.isBooleanQuery(request.getQuery())) {
            SearchEntityType primaryEntity = (validatedEntities.size() == 1) ? validatedEntities.get(0) : null;
            try {
                booleanExpression = booleanSearchService.parseAndValidate(request.getQuery(), primaryEntity, principal)
                        .orElse(null);
            } catch (BooleanQueryValidationException ex) {
                String errorMsg = ex.getFieldErrors().getOrDefault("query", ex.getMessage());
                fieldErrors.put("query", errorMsg);
            }
        }

        // 7c. Deterministic Natural-Language Query Parsing (Module 62)
        com.hyrrapp.search.naturallanguage.DeterministicQueryInterpretationDto naturalLanguageInterpretation = null;
        if (booleanExpression == null && naturalLanguageSearchService != null && naturalLanguageSearchService.isNaturalLanguageQuery(request.getQuery())) {
            naturalLanguageInterpretation = naturalLanguageSearchService.interpret(request.getQuery(), principal).orElse(null);
            if (naturalLanguageInterpretation != null) {
                if ((request.getEntityTypes() == null || request.getEntityTypes().isEmpty()) && naturalLanguageInterpretation.getSearchDomain() != null) {
                    if (entityRegistry.isRegistered(naturalLanguageInterpretation.getSearchDomain()) && entityRegistry.get(naturalLanguageInterpretation.getSearchDomain()).isActive()) {
                        validatedEntities = new ArrayList<>(List.of(naturalLanguageInterpretation.getSearchDomain()));
                    }
                }
                SearchEntityType targetEntity = (validatedEntities.size() == 1) ? validatedEntities.get(0) : naturalLanguageInterpretation.getSearchDomain();
                booleanExpression = naturalLanguageSearchService.compileToAst(naturalLanguageInterpretation, targetEntity, principal).orElse(null);
            }
        }

        if (!fieldErrors.isEmpty()) {
            String summary = "Validation failed: " + String.join("; ",
                    fieldErrors.entrySet().stream()
                            .map(e -> e.getKey() + ": " + e.getValue())
                            .toList());
            throw new SearchRequestValidationException(summary, fieldErrors);
        }

        // 8. Enforce role authorization for restricted entity types (CANDIDATE, DOCUMENT)
        enforceDomainAuthorization(validatedEntities, principal);

        // 9. Enforce server-side tenant boundary (client-supplied tenantId cannot override principal)
        Long effectiveTenantId = resolveAndValidateTenantContext(
                request.getTenantId(), normalizedFilterMap, validatedEntities, principal
        );

        String correlationId = CorrelationContext.getCorrelationId();
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = CorrelationContext.sanitizeOrGenerate(null);
        }

        // 10. Interpret normalized query for governed synonyms and typo recovery (Module 21)
        InterpretedSearchQuery interpretedQuery = queryInterpreter.interpret(normalizedQuery, validatedEntities);

        return ValidatedSearchCriteria.builder()
                .correlationId(correlationId)
                .sanitizedQuery(sanitizedQuery)
                .normalizedQuery(normalizedQuery)
                .interpretedQuery(interpretedQuery)
                .booleanExpression(booleanExpression)
                .naturalLanguageInterpretation(naturalLanguageInterpretation)
                .entityTypes(Collections.unmodifiableList(validatedEntities))
                .filters(Collections.unmodifiableList(validatedFilters))
                .normalizedFilterMap(Collections.unmodifiableMap(normalizedFilterMap))
                .page(validPage)
                .size(validSize)
                .sort(validSortOption.getCanonicalKey())
                .sortOption(validSortOption)
                .requestedFacets(Collections.unmodifiableList(validatedFacets))
                .effectiveTenantId(effectiveTenantId)
                .principal(principal)
                .build();
    }

    private NormalizedSearchQuery validateAndNormalizeQuery(String rawQuery, Map<String, String> fieldErrors) {
        if (rawQuery == null || rawQuery.isBlank()) {
            fieldErrors.put("query", "Search query is required and must not be blank");
            return NormalizedSearchQuery.empty("Search query is required and must not be blank");
        }

        // Check DSL injection markers on raw input before normalization so normalization can never mask DSL syntax
        if (rawQuery.contains("{") || rawQuery.contains("}")) {
            fieldErrors.put("query", "Raw JSON or OpenSearch DSL syntax is not permitted in search query");
            return NormalizedSearchQuery.empty("Raw JSON or OpenSearch DSL syntax is not permitted in search query");
        }

        String rawLower = rawQuery.toLowerCase(Locale.ROOT);
        for (String token : PROHIBITED_DSL_TOKENS) {
            if (rawLower.contains(token)) {
                fieldErrors.put("query", "Prohibited query DSL token detected in search query");
                return NormalizedSearchQuery.empty("Prohibited query DSL token detected in search query");
            }
        }

        NormalizedSearchQuery normalized = queryNormalizer.normalize(rawQuery);
        if (!normalized.isValidSearchable()) {
            fieldErrors.put("query", normalized.getDiagnosticReason() != null
                    ? normalized.getDiagnosticReason()
                    : "Search query must contain valid searchable characters");
            return normalized;
        }

        // Verify normalized display and matching text also remain free of prohibited DSL tokens
        String normLower = normalized.getCanonicalDisplayQuery().toLowerCase(Locale.ROOT);
        for (String token : PROHIBITED_DSL_TOKENS) {
            if (normLower.contains(token)) {
                fieldErrors.put("query", "Prohibited query DSL token detected in search query");
                return normalized;
            }
        }

        return normalized;
    }

    private List<SearchEntityType> validateEntityTypes(List<String> requestedTypes, Map<String, String> fieldErrors) {
        if (requestedTypes == null || requestedTypes.isEmpty()) {
            return List.of(SearchEntityType.JOB, SearchEntityType.COMPANY);
        }

        if (requestedTypes.size() > MAX_ENTITY_TYPES) {
            fieldErrors.put("entityTypes", "Requested entityTypes collection exceeds maximum permitted size of " + MAX_ENTITY_TYPES);
            return List.of();
        }

        List<SearchEntityType> result = new ArrayList<>();
        Set<SearchEntityType> seen = new LinkedHashSet<>();

        for (String raw : requestedTypes) {
            if (raw == null || raw.isBlank()) {
                fieldErrors.put("entityTypes", "Entity type entry must not be null or blank");
                continue;
            }

            try {
                SearchEntityType type = SearchEntityType.fromCode(raw.trim());
                if (!entityRegistry.isRegistered(type) || !entityRegistry.get(type).isActive()) {
                    fieldErrors.put("entityTypes", "Entity type '" + raw + "' is not active in the canonical registry");
                } else if (seen.add(type)) {
                    result.add(type);
                }
            } catch (IllegalArgumentException ex) {
                fieldErrors.put("entityTypes", "Unsupported or unknown entity type: '" + raw + "'");
            }
        }

        return result;
    }

    private int validatePage(Integer page, Map<String, String> fieldErrors) {
        if (page == null) {
            return 0;
        }
        if (page < 0) {
            fieldErrors.put("page", "Page index must not be negative");
            return 0;
        }
        if (page > MAX_PAGE_INDEX) {
            fieldErrors.put("page", "Deep pagination limit exceeded. Maximum page index is " + MAX_PAGE_INDEX);
            return MAX_PAGE_INDEX;
        }
        return page;
    }

    private int validateSize(Integer size, Map<String, String> fieldErrors) {
        if (size == null) {
            return DEFAULT_PAGE_SIZE;
        }
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
            fieldErrors.put("size", "Page size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
            return DEFAULT_PAGE_SIZE;
        }
        return size;
    }

    private void validatePaginationWindow(int validPage, int validSize, Map<String, String> fieldErrors) {
        if (fieldErrors.containsKey("page") || fieldErrors.containsKey("size")) {
            return;
        }
        long endWindow = ((long) validPage + 1L) * (long) validSize;
        if (endWindow > MAX_RESULT_WINDOW) {
            fieldErrors.put("page", "Deep pagination window exceeded: (page + 1) * size (" + endWindow
                    + ") exceeds maximum supported result window of " + MAX_RESULT_WINDOW);
        }
    }

    private SearchSortOption validateSort(
            String rawSort,
            List<SearchEntityType> validatedEntities,
            Map<String, String> fieldErrors) {

        Optional<SearchSortOption> resolved = sortRegistry.resolve(rawSort);
        if (resolved.isEmpty()) {
            fieldErrors.put("sort", "Unsupported or malformed sort parameter: '" + rawSort + "'");
            return sortRegistry.resolve("relevance").orElseThrow();
        }

        SearchSortOption option = resolved.get();
        if (!validatedEntities.isEmpty() && !sortRegistry.isSupportedForAllEntities(option, validatedEntities)) {
            fieldErrors.put("sort", "Sort option '" + option.getCanonicalKey()
                    + "' is not supported for one or more requested entity types");
        }
        return option;
    }

    private List<SearchFilterCriterion> validateFilters(
            List<SearchFilterCriterion> filters,
            List<SearchEntityType> entityTypes,
            Map<String, Object> normalizedFilterMap,
            Map<String, String> fieldErrors) {

        if (filters == null || filters.isEmpty()) {
            return List.of();
        }

        if (filters.size() > MAX_FILTERS) {
            fieldErrors.put("filters", "Filter collection exceeds maximum permitted size of " + MAX_FILTERS);
            return List.of();
        }

        List<SearchFilterCriterion> validated = new ArrayList<>();

        for (int i = 0; i < filters.size(); i++) {
            SearchFilterCriterion criterion = filters.get(i);
            if (criterion == null) {
                fieldErrors.put("filters[" + i + "]", "Filter criterion must not be null");
                continue;
            }

            if (criterion.getUnknownFields() != null && !criterion.getUnknownFields().isEmpty()) {
                fieldErrors.put("filters[" + i + "]", "Unrecognized properties in filter criterion: "
                        + String.join(", ", criterion.getUnknownFields().keySet()));
                continue;
            }

            String field = criterion.getField() != null ? criterion.getField().trim() : "";
            if (field.isEmpty()) {
                fieldErrors.put("filters[" + i + "].field", "Filter field name is required");
                continue;
            }

            if (field.startsWith("_") || "tenantId".equalsIgnoreCase(field) || "script".equalsIgnoreCase(field) || "query".equalsIgnoreCase(field)) {
                fieldErrors.put("filters." + field, "Prohibited or reserved filter field: '" + field + "'");
                continue;
            }

            Optional<SearchFilterFieldDefinition> defOpt = filterFieldRegistry.findByPublicField(field);
            if (defOpt.isEmpty() || !filterFieldRegistry.isSupportedForAnyEntity(defOpt.get(), entityTypes)) {
                fieldErrors.put("filters." + field, "Unsupported filter field '" + field + "' for requested entity types");
                continue;
            }
            SearchFilterFieldDefinition def = defOpt.get();

            SearchFilterOperator op;
            try {
                op = SearchFilterOperator.fromString(criterion.getOperator());
            } catch (IllegalArgumentException ex) {
                fieldErrors.put("filters." + field + ".operator", ex.getMessage());
                continue;
            }

            if (!def.supportsOperator(op)) {
                fieldErrors.put("filters." + field + ".operator",
                        "Operator '" + op + "' is not permitted for filter field '" + field + "'");
                continue;
            }

            Object val = criterion.getValue();
            if (val == null) {
                fieldErrors.put("filters." + field + ".value", "Filter value must not be null");
                continue;
            }

            if (val instanceof Map<?, ?>) {
                fieldErrors.put("filters." + field + ".value", "Arbitrary nested objects are not permitted as filter values");
                continue;
            }

            if (val instanceof Collection<?> col) {
                if (op != SearchFilterOperator.IN) {
                    fieldErrors.put("filters." + field + ".operator", "Collection filter values are only permitted with the IN operator");
                    continue;
                }
                if (col.isEmpty() || col.size() > MAX_IN_VALUES) {
                    fieldErrors.put("filters." + field + ".value", "Filter collection size must be between 1 and " + MAX_IN_VALUES);
                    continue;
                }
                boolean hasComplexItem = col.stream().anyMatch(item -> item == null || item instanceof Map<?, ?> || item instanceof Collection<?>);
                if (hasComplexItem) {
                    fieldErrors.put("filters." + field + ".value", "Filter collection must contain only non-null scalar values");
                    continue;
                }
            } else if (op == SearchFilterOperator.IN) {
                // Allow single scalar with IN or require collection; normalize scalar into a 1-element list
                val = List.of(val);
            }

            Object normalizedVal = validateAndNormalizeFilterValue(def, op, val, fieldErrors);
            if (normalizedVal != null) {
                normalizedFilterMap.put(field, normalizedVal);
                validated.add(SearchFilterCriterion.builder()
                        .field(field)
                        .operator(op.name())
                        .value(normalizedVal)
                        .build());
            }
        }

        // Cross-field salary bounds check
        Object minObj = normalizedFilterMap.get("salaryMin");
        Object maxObj = normalizedFilterMap.get("salaryMax");
        if (minObj instanceof Integer minSal && maxObj instanceof Integer maxSal) {
            if (minSal > maxSal) {
                fieldErrors.put("filters.salaryMin", "Minimum salary cannot exceed maximum salary");
            }
        }

        return validated;
    }

    private Object validateAndNormalizeFilterValue(
            SearchFilterFieldDefinition def,
            SearchFilterOperator op,
            Object val,
            Map<String, String> fieldErrors) {

        String field = def.getPublicField();
        if (op == SearchFilterOperator.IN && val instanceof Collection<?> col) {
            List<Object> normalizedItems = new ArrayList<>(col.size());
            for (Object item : col) {
                Object normItem = validateSingleScalarValue(def, item, fieldErrors);
                if (normItem == null) {
                    return null;
                }
                normalizedItems.add(normItem);
            }
            return List.copyOf(normalizedItems);
        }

        return validateSingleScalarValue(def, val, fieldErrors);
    }

    private Object validateSingleScalarValue(
            SearchFilterFieldDefinition def,
            Object val,
            Map<String, String> fieldErrors) {

        String field = def.getPublicField();
        FilterValueType valueType = def.getValueType();

        switch (valueType) {
            case INTEGER -> {
                if (val instanceof Number num && !(val instanceof Double || val instanceof Float)) {
                    long longVal = num.longValue();
                    if (longVal < 0 || longVal > 100_000_000L) {
                        fieldErrors.put("filters." + field, "Numeric filter '" + field + "' is out of permitted bounds");
                        return null;
                    }
                    return num.intValue();
                } else {
                    fieldErrors.put("filters." + field, "Filter '" + field + "' requires an integer value");
                    return null;
                }
            }
            case LONG_ID -> {
                if (val instanceof Number num && !(val instanceof Double || val instanceof Float)) {
                    long longVal = num.longValue();
                    if (longVal <= 0 || longVal > 100_000_000_000L) {
                        fieldErrors.put("filters." + field, "Identifier filter '" + field + "' must be a positive integer");
                        return null;
                    }
                    return longVal;
                } else {
                    fieldErrors.put("filters." + field, "Filter '" + field + "' requires a numeric identifier value");
                    return null;
                }
            }
            case BOOLEAN -> {
                if (val instanceof Boolean boolVal) {
                    return boolVal;
                } else {
                    fieldErrors.put("filters." + field, "Filter '" + field + "' requires a boolean value (true/false)");
                    return null;
                }
            }
            case KEYWORD_ENUM -> {
                if (!(val instanceof String)) {
                    fieldErrors.put("filters." + field, "Filter '" + field + "' requires a string value");
                    return null;
                }
                String upper = ((String) val).trim().toUpperCase(Locale.ROOT);
                if (!def.getAllowedEnumValues().contains(upper)) {
                    fieldErrors.put("filters." + field, "Invalid " + field + " '" + val
                            + "'. Allowed: " + String.join(", ", def.getAllowedEnumValues()));
                    return null;
                }
                return upper;
            }
            case STRING -> {
                if (!(val instanceof String strVal)) {
                    fieldErrors.put("filters." + field, "Filter '" + field + "' requires a string value");
                    return null;
                }
                String trimmed = strVal.trim();
                if (trimmed.isEmpty() || trimmed.length() > 150) {
                    fieldErrors.put("filters." + field, "String filter '" + field + "' must be between 1 and 150 characters");
                    return null;
                }
                if (trimmed.contains("{") || trimmed.contains("}")) {
                    fieldErrors.put("filters." + field, "Prohibited DSL syntax in filter '" + field + "'");
                    return null;
                }
                return trimmed;
            }
        }
        return null;
    }

    private List<String> validateFacets(
            List<String> requestedFacets,
            List<SearchEntityType> validatedEntities,
            Map<String, String> fieldErrors) {

        if (requestedFacets == null || requestedFacets.isEmpty()) {
            return List.of();
        }

        if (requestedFacets.size() > MAX_FACETS) {
            fieldErrors.put("facets", "Requested facets collection exceeds maximum permitted size of " + MAX_FACETS);
            return List.of();
        }

        Set<String> deduplicated = new LinkedHashSet<>();
        for (String rawKey : requestedFacets) {
            if (rawKey == null || rawKey.isBlank()) {
                fieldErrors.put("facets", "Facet key must not be null or blank");
                continue;
            }
            String trimmed = rawKey.trim();
            Optional<SearchFacetDefinition> defOpt = facetRegistry.findByPublicKey(trimmed);
            if (defOpt.isEmpty() || !facetRegistry.isSupportedForAnyEntity(defOpt.get(), validatedEntities)) {
                fieldErrors.put("facets." + trimmed, "Unsupported facet '" + trimmed + "' for requested entity types");
                continue;
            }
            deduplicated.add(defOpt.get().getPublicFacetKey());
        }

        return List.copyOf(deduplicated);
    }

    private void enforceDomainAuthorization(List<SearchEntityType> entities, SearchPrincipal principal) {
        authorizationService.assertDomainAccess(entities, principal);
    }

    private Long resolveAndValidateTenantContext(
            Long requestedTenantId,
            Map<String, Object> normalizedFilterMap,
            List<SearchEntityType> entities,
            SearchPrincipal principal) {
        Long effectiveTenantId = authorizationService.resolveEffectiveTenantId(requestedTenantId, principal);
        authorizationService.validateTenantFilterBoundaries(normalizedFilterMap, entities, principal);
        return effectiveTenantId;
    }

    private boolean hasRecruiterOrAdminRole(SearchPrincipal principal) {
        return authorizationService.isRecruiterOrAdmin(principal);
    }

    private boolean isPlatformAdmin(SearchPrincipal principal) {
        return authorizationService.isPlatformAdmin(principal);
    }
}
