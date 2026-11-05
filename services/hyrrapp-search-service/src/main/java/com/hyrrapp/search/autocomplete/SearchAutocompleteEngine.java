package com.hyrrapp.search.autocomplete;

import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.normalization.SearchQueryNormalizer;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.RecruitmentDocumentSearchProjectionRepository;
import com.hyrrapp.search.retrieval.SearchIndexAliasResolver;
import com.hyrrapp.search.retrieval.SearchableFieldCatalog;
import com.hyrrapp.search.security.DefaultSearchAuthorizationService;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.json.JsonData;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.SortOrder;
import org.opensearch.client.opensearch._types.query_dsl.BoolQuery;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core Search Autocomplete and Typeahead Engine for HUSP (Module 32).
 *
 * <p>Key architectural properties:
 * <ul>
 *   <li><b>Strict Input Validation:</b> Rejects unbounded queries, malformed domain codes,
 *       and enforces configurable min/max query length.</li>
 *   <li><b>Short Query Safety:</b> Queries below {@code minQueryLength} immediately return
 *       an empty suggestion response without executing backend or OpenSearch queries.</li>
 *   <li><b>Tenant Isolation & Authorization:</b> Candidate suggestions strictly require recruiter/admin
 *       authorization. Recruitment documents strictly require matching {@code effectiveTenantId}.</li>
 *   <li><b>Deterministic Ordering:</b> Exact prefix matches rank first, followed by token prefix matches,
 *       followed by partial matches, with deterministic tie-breaking.</li>
 *   <li><b>Dual-Mode Retrieval:</b> Queries OpenSearch when configured and operational; falls back
 *       gracefully to verified local projections for hermetic testing and offline resilience.</li>
 * </ul>
 */
@Slf4j
@Service
public class SearchAutocompleteEngine {

    private static final Set<String> CANDIDATE_AUTHORIZED_ROLES = Set.of(
            "ROLE_RECRUITER",
            "ROLE_HIRING_MANAGER",
            "ROLE_COMPANY_ADMIN",
            "ROLE_COMPANY_OWNER",
            "ROLE_ADMIN",
            "ROLE_SUPER_ADMIN",
            "ROLE_SUPERADMIN",
            "ROLE_INTERNAL_SERVICE"
    );

    private final SearchQueryNormalizer queryNormalizer;
    private final SearchIndexAliasResolver aliasResolver;
    private final SearchableFieldCatalog fieldCatalog;
    private final OpenSearchProperties openSearchProperties;
    private final ObjectProvider<OpenSearchClient> openSearchClientProvider;
    private final JobSearchProjectionRepository jobRepository;
    private final CompanySearchProjectionRepository companyRepository;
    private final CandidateSearchProjectionRepository candidateRepository;
    private final RecruitmentDocumentSearchProjectionRepository documentRepository;
    private final SearchAutocompleteProperties properties;
    private final SearchAuthorizationService authorizationService;

    private final Map<String, CacheEntry> inMemoryCache = new ConcurrentHashMap<>();

    private record CacheEntry(AutocompleteResponse response, long expiresAtMillis) {}

    public SearchAutocompleteEngine(
            SearchQueryNormalizer queryNormalizer,
            SearchIndexAliasResolver aliasResolver,
            SearchableFieldCatalog fieldCatalog,
            OpenSearchProperties openSearchProperties,
            ObjectProvider<OpenSearchClient> openSearchClientProvider,
            JobSearchProjectionRepository jobRepository,
            CompanySearchProjectionRepository companyRepository,
            CandidateSearchProjectionRepository candidateRepository,
            RecruitmentDocumentSearchProjectionRepository documentRepository,
            SearchAutocompleteProperties properties) {
        this(
                queryNormalizer,
                aliasResolver,
                fieldCatalog,
                openSearchProperties,
                openSearchClientProvider,
                jobRepository,
                companyRepository,
                candidateRepository,
                documentRepository,
                properties,
                new DefaultSearchAuthorizationService()
        );
    }

    @Autowired
    public SearchAutocompleteEngine(
            SearchQueryNormalizer queryNormalizer,
            SearchIndexAliasResolver aliasResolver,
            SearchableFieldCatalog fieldCatalog,
            OpenSearchProperties openSearchProperties,
            ObjectProvider<OpenSearchClient> openSearchClientProvider,
            JobSearchProjectionRepository jobRepository,
            CompanySearchProjectionRepository companyRepository,
            CandidateSearchProjectionRepository candidateRepository,
            RecruitmentDocumentSearchProjectionRepository documentRepository,
            SearchAutocompleteProperties properties,
            SearchAuthorizationService authorizationService) {

        this.queryNormalizer = queryNormalizer != null ? queryNormalizer : new DefaultSearchQueryNormalizer();
        this.aliasResolver = aliasResolver;
        this.fieldCatalog = fieldCatalog;
        this.openSearchProperties = openSearchProperties;
        this.openSearchClientProvider = openSearchClientProvider;
        this.jobRepository = jobRepository;
        this.companyRepository = companyRepository;
        this.candidateRepository = candidateRepository;
        this.documentRepository = documentRepository;
        this.properties = properties != null ? properties : new SearchAutocompleteProperties();
        this.authorizationService = authorizationService != null ? authorizationService : new DefaultSearchAuthorizationService();
    }

    public SearchAutocompleteEngine(
            JobSearchProjectionRepository jobRepository,
            CompanySearchProjectionRepository companyRepository,
            CandidateSearchProjectionRepository candidateRepository,
            RecruitmentDocumentSearchProjectionRepository documentRepository) {
        this(
                new DefaultSearchQueryNormalizer(),
                null,
                null,
                new OpenSearchProperties(),
                null,
                jobRepository,
                companyRepository,
                candidateRepository,
                documentRepository,
                new SearchAutocompleteProperties()
        );
    }

    /**
     * Executes autocomplete and typeahead retrieval across authorized domains.
     *
     * @param rawQuery       incoming query string typed by user
     * @param domainFilter   optional domain filter code (e.g. "job", "candidate", "company", "document")
     * @param requestedLimit optional maximum number of suggestions (bounded by configuration)
     * @param principal      authenticated caller principal (may be null for anonymous public searches)
     * @return structured, deterministic {@link AutocompleteResponse}
     */
    public AutocompleteResponse autocomplete(
            String rawQuery,
            String domainFilter,
            Integer requestedLimit,
            SearchPrincipal principal) {

        long startTime = System.currentTimeMillis();

        // 1. Validate query input presence and max length
        if (rawQuery == null || rawQuery.trim().isEmpty()) {
            return buildEmptyResponse(rawQuery != null ? rawQuery : "", "", List.of(), startTime);
        }

        if (rawQuery.length() > properties.getMaxQueryLength()) {
            throw new SearchRequestValidationException(
                    "query",
                    "Query length exceeds maximum allowed (" + properties.getMaxQueryLength() + " characters)"
            );
        }

        // 2. Safe normalization (Module 19)
        NormalizedSearchQuery normalized = queryNormalizer.normalize(rawQuery);
        String normQuery = normalized != null && normalized.getNormalizedMatchingQuery() != null
                ? normalized.getNormalizedMatchingQuery()
                : rawQuery.trim().toLowerCase(Locale.ROOT);

        // 3. Minimum query length check
        if (normQuery.length() < properties.getMinQueryLength()) {
            return buildEmptyResponse(rawQuery, normQuery, List.of(), startTime);
        }

        // 4. Validate limit
        int limit = requestedLimit != null ? requestedLimit : properties.getDefaultLimit();
        if (limit < 1 || limit > properties.getMaxLimit()) {
            throw new SearchRequestValidationException(
                    "limit",
                    "Suggestion limit must be between 1 and " + properties.getMaxLimit()
            );
        }

        // 5. Resolve and validate target domains and permissions
        List<SearchEntityType> targetDomains = resolveTargetDomains(domainFilter, principal);

        // 6. Check cache if enabled
        Long effectiveTenantId = resolveEffectiveTenantId(principal);
        boolean candidateAccess = hasCandidateAccess(principal);
        String cacheKey = normQuery + "|" + (domainFilter != null ? domainFilter.toLowerCase(Locale.ROOT) : "ALL")
                + "|" + (effectiveTenantId != null ? effectiveTenantId : "NONE") + "|" + candidateAccess;

        if (properties.isCacheEnabled()) {
            CacheEntry cached = inMemoryCache.get(cacheKey);
            if (cached != null && cached.expiresAtMillis > System.currentTimeMillis()) {
                return cached.response;
            }
        }

        // 7. Multi-domain suggestion retrieval
        List<AutocompleteSuggestionDto> allSuggestions = new ArrayList<>();
        for (SearchEntityType domain : targetDomains) {
            List<AutocompleteSuggestionDto> domainSuggestions = retrieveSuggestionsForDomain(
                    domain, normQuery, limit, effectiveTenantId
            );
            allSuggestions.addAll(domainSuggestions);
        }

        // 8. Classify match quality and score suggestions deterministically
        for (AutocompleteSuggestionDto suggestion : allSuggestions) {
            classifyAndScore(suggestion, normQuery);
        }

        // 9. Deterministic sorting: match score DESC -> domain priority ASC -> label ASC -> canonicalId ASC
        allSuggestions.sort(buildSuggestionComparator());

        // 10. Bound and truncate to requested limit
        List<AutocompleteSuggestionDto> finalSuggestions = allSuggestions.stream()
                .limit(limit)
                .toList();

        List<String> queriedDomainCodes = targetDomains.stream()
                .map(SearchEntityType::getCode)
                .toList();

        AutocompleteResponse response = AutocompleteResponse.builder()
                .query(rawQuery)
                .normalizedQuery(normQuery)
                .totalSuggestions(finalSuggestions.size())
                .suggestions(finalSuggestions)
                .queriedDomains(queriedDomainCodes)
                .executionTimeMs(System.currentTimeMillis() - startTime)
                .build();

        // 11. Populate cache if enabled
        if (properties.isCacheEnabled()) {
            if (inMemoryCache.size() >= properties.getMaxCacheEntries()) {
                inMemoryCache.clear(); // Safe eviction
            }
            inMemoryCache.put(cacheKey, new CacheEntry(response, System.currentTimeMillis() + (properties.getCacheTtlSeconds() * 1000L)));
        }

        return response;
    }

    private List<SearchEntityType> resolveTargetDomains(String domainFilter, SearchPrincipal principal) {
        boolean candidateAccess = hasCandidateAccess(principal);
        Long effectiveTenantId = resolveEffectiveTenantId(principal);

        if (domainFilter != null && !domainFilter.isBlank()) {
            SearchEntityType requestedDomain;
            try {
                requestedDomain = SearchEntityType.fromCode(domainFilter);
            } catch (IllegalArgumentException ex) {
                throw new SearchRequestValidationException("domain", "Unsupported domain: " + domainFilter);
            }

            if (requestedDomain == SearchEntityType.CANDIDATE && !candidateAccess) {
                throw new AccessDeniedException("Recruiter, company admin, or administrator authorization required to search talent database");
            }
            if (requestedDomain == SearchEntityType.DOCUMENT && effectiveTenantId == null) {
                throw new AccessDeniedException("Authentication and tenant context required to search recruitment documents");
            }

            return List.of(requestedDomain);
        }

        List<SearchEntityType> domains = new ArrayList<>(4);
        domains.add(SearchEntityType.JOB);
        domains.add(SearchEntityType.COMPANY);

        if (candidateAccess) {
            domains.add(SearchEntityType.CANDIDATE);
        }
        if (effectiveTenantId != null) {
            domains.add(SearchEntityType.DOCUMENT);
        }

        return Collections.unmodifiableList(domains);
    }

    private List<AutocompleteSuggestionDto> retrieveSuggestionsForDomain(
            SearchEntityType domain,
            String normQuery,
            int limit,
            Long effectiveTenantId) {

        // Try OpenSearch first if operational
        if (isOpenSearchActive()) {
            try {
                return retrieveFromOpenSearch(domain, normQuery, limit, effectiveTenantId);
            } catch (Exception ex) {
                log.warn("OpenSearch typeahead retrieval failed for domain [{}]: {}; falling back to local projections",
                        domain, ex.getMessage());
            }
        }

        // Local projection repository fallback
        return retrieveFromLocalRepository(domain, normQuery, limit, effectiveTenantId);
    }

    private List<AutocompleteSuggestionDto> retrieveFromLocalRepository(
            SearchEntityType domain,
            String normQuery,
            int limit,
            Long effectiveTenantId) {

        String queryLower = normQuery.toLowerCase(Locale.ROOT);
        List<AutocompleteSuggestionDto> results = new ArrayList<>();

        switch (domain) {
            case JOB -> {
                if (jobRepository != null) {
                    List<JobSearchProjection> jobs = jobRepository.findByStatus("ACTIVE");
                    for (JobSearchProjection job : jobs) {
                        String title = job.getTitle();
                        String company = job.getCompanyName();
                        String skills = job.getSkills();

                        boolean matches = (title != null && title.toLowerCase(Locale.ROOT).contains(queryLower))
                                || (company != null && company.toLowerCase(Locale.ROOT).contains(queryLower))
                                || (skills != null && skills.toLowerCase(Locale.ROOT).contains(queryLower));

                        if (matches) {
                            results.add(AutocompleteSuggestionDto.builder()
                                    .id(String.valueOf(job.getId()))
                                    .canonicalId("job:" + job.getId())
                                    .domain("job")
                                    .label(title != null ? title : "Job Requisition")
                                    .secondaryLabel(company)
                                    .navigationPath("/jobs/" + job.getId())
                                    .build());
                        }
                    }
                }
            }
            case COMPANY -> {
                if (companyRepository != null) {
                    List<CompanySearchProjection> companies = companyRepository.findByStatus("ACTIVE");
                    for (CompanySearchProjection company : companies) {
                        String name = company.getName();
                        String industry = company.getIndustry();

                        boolean matches = (name != null && name.toLowerCase(Locale.ROOT).contains(queryLower))
                                || (industry != null && industry.toLowerCase(Locale.ROOT).contains(queryLower));

                        if (matches) {
                            results.add(AutocompleteSuggestionDto.builder()
                                    .id(String.valueOf(company.getId()))
                                    .canonicalId("company:" + company.getId())
                                    .domain("company")
                                    .label(name != null ? name : "Company")
                                    .secondaryLabel(industry)
                                    .navigationPath("/companies/" + company.getId())
                                    .build());
                        }
                    }
                }
            }
            case CANDIDATE -> {
                if (candidateRepository != null) {
                    List<CandidateSearchProjection> candidates = candidateRepository.findAll();
                    for (CandidateSearchProjection cand : candidates) {
                        if (Boolean.FALSE.equals(cand.getSearchable())) {
                            continue;
                        }
                        String fullName = cand.getFullName();
                        String headline = cand.getHeadline();
                        String skills = cand.getSkills();

                        boolean matches = (fullName != null && fullName.toLowerCase(Locale.ROOT).contains(queryLower))
                                || (headline != null && headline.toLowerCase(Locale.ROOT).contains(queryLower))
                                || (skills != null && skills.toLowerCase(Locale.ROOT).contains(queryLower));

                        if (matches) {
                            results.add(AutocompleteSuggestionDto.builder()
                                    .id(String.valueOf(cand.getId()))
                                    .canonicalId("candidate:" + cand.getId())
                                    .domain("candidate")
                                    .label(fullName != null ? fullName : "Candidate Profile")
                                    .secondaryLabel(headline)
                                    .navigationPath("/candidates/" + cand.getId())
                                    .build());
                        }
                    }
                }
            }
            case DOCUMENT -> {
                if (documentRepository != null && effectiveTenantId != null) {
                    List<RecruitmentDocumentSearchProjection> docs = documentRepository.findByIsActiveTrue();
                    for (RecruitmentDocumentSearchProjection doc : docs) {
                        // Strict tenant isolation guard
                        if (!Objects.equals(effectiveTenantId, doc.getCompanyId())) {
                            continue;
                        }
                        String title = doc.getTitle();
                        String category = doc.getDocumentCategory();

                        boolean matches = (title != null && title.toLowerCase(Locale.ROOT).contains(queryLower))
                                || (category != null && category.toLowerCase(Locale.ROOT).contains(queryLower));

                        if (matches) {
                            results.add(AutocompleteSuggestionDto.builder()
                                    .id(String.valueOf(doc.getId()))
                                    .canonicalId("document:" + doc.getId())
                                    .domain("document")
                                    .label(title != null ? title : "Document")
                                    .secondaryLabel(category)
                                    .navigationPath("/documents/" + doc.getId())
                                    .build());
                        }
                    }
                }
            }
            default -> log.debug("Skipping unsupported local autocomplete domain: {}", domain);
        }

        return results;
    }

    private List<AutocompleteSuggestionDto> retrieveFromOpenSearch(
            SearchEntityType domain,
            String normQuery,
            int limit,
            Long effectiveTenantId) throws IOException {

        OpenSearchClient client = openSearchClientProvider.getIfAvailable();
        if (client == null || aliasResolver == null) {
            return List.of();
        }

        String targetAlias = aliasResolver.resolveReadAlias(domain);
        int fetchSize = Math.min(limit * 2, 50);

        BoolQuery.Builder bool = new BoolQuery.Builder();

        // 1. Prefix and phrase-prefix clauses on primary and secondary fields
        bool.should(Query.of(q -> q.prefix(p -> p.field("title.raw").value(normQuery).boost(4.0f))));
        bool.should(Query.of(q -> q.matchPhrasePrefix(m -> m.field("title").query(normQuery).boost(3.0f))));

        switch (domain) {
            case JOB -> {
                bool.should(Query.of(q -> q.prefix(p -> p.field("attributes.companyName.raw").value(normQuery).boost(2.0f))));
                bool.should(Query.of(q -> q.prefix(p -> p.field("attributes.skills").value(normQuery).boost(2.0f))));
                bool.filter(Query.of(q -> q.term(t -> t.field("attributes.status").value(FieldValue.of("ACTIVE")))));
            }
            case COMPANY -> {
                bool.should(Query.of(q -> q.prefix(p -> p.field("attributes.industry").value(normQuery).boost(2.0f))));
                bool.filter(Query.of(q -> q.term(t -> t.field("attributes.status").value(FieldValue.of("ACTIVE")))));
            }
            case CANDIDATE -> {
                bool.should(Query.of(q -> q.prefix(p -> p.field("attributes.skills").value(normQuery).boost(2.0f))));
                bool.should(Query.of(q -> q.matchPhrasePrefix(m -> m.field("attributes.headline").query(normQuery).boost(1.5f))));
                bool.filter(Query.of(q -> q.term(t -> t.field("attributes.searchable").value(FieldValue.of(true)))));
            }
            case DOCUMENT -> {
                bool.should(Query.of(q -> q.prefix(p -> p.field("attributes.documentCategory").value(normQuery).boost(2.0f))));
                bool.filter(Query.of(q -> q.term(t -> t.field("attributes.isActive").value(FieldValue.of(true)))));
                if (effectiveTenantId != null) {
                    bool.filter(Query.of(q -> q.term(t -> t.field("tenantId").value(FieldValue.of(String.valueOf(effectiveTenantId))))));
                }
            }
            default -> {}
        }
        bool.minimumShouldMatch("1");

        SearchRequest searchRequest = new SearchRequest.Builder()
                .index(targetAlias)
                .query(Query.of(q -> q.bool(bool.build())))
                .size(fetchSize)
                .sort(s -> s.score(sc -> sc.order(SortOrder.Desc)))
                .build();

        SearchResponse<Map> response = client.search(searchRequest, Map.class);
        List<AutocompleteSuggestionDto> suggestions = new ArrayList<>();

        if (response.hits() != null && response.hits().hits() != null) {
            for (Hit<Map> hit : response.hits().hits()) {
                Map<?, ?> source = hit.source();
                if (source == null) continue;

                String id = String.valueOf(source.get("sourceId") != null ? source.get("sourceId") : source.get("id"));
                String label = source.get("title") != null ? source.get("title").toString() : "";
                String secondary = extractSecondaryLabelFromMap(domain, source);

                suggestions.add(AutocompleteSuggestionDto.builder()
                        .id(id)
                        .canonicalId(domain.getCode() + ":" + id)
                        .domain(domain.getCode())
                        .label(label)
                        .secondaryLabel(secondary)
                        .navigationPath("/" + domain.getCollectionName() + "/" + id)
                        .score(hit.score())
                        .build());
            }
        }

        return suggestions;
    }

    private String extractSecondaryLabelFromMap(SearchEntityType domain, Map<?, ?> source) {
        Object attrsObj = source.get("attributes");
        if (!(attrsObj instanceof Map<?, ?> attrs)) {
            return null;
        }
        return switch (domain) {
            case JOB -> attrs.get("companyName") != null ? attrs.get("companyName").toString() : null;
            case COMPANY -> attrs.get("industry") != null ? attrs.get("industry").toString() : null;
            case CANDIDATE -> attrs.get("headline") != null ? attrs.get("headline").toString() : null;
            case DOCUMENT -> attrs.get("documentCategory") != null ? attrs.get("documentCategory").toString() : null;
            default -> null;
        };
    }

    private void classifyAndScore(AutocompleteSuggestionDto suggestion, String normQuery) {
        String label = suggestion.getLabel() != null ? suggestion.getLabel() : "";
        String secondary = suggestion.getSecondaryLabel() != null ? suggestion.getSecondaryLabel() : "";

        String labelLower = label.toLowerCase(Locale.ROOT);
        String queryLower = normQuery.toLowerCase(Locale.ROOT);
        String secondaryLower = secondary.toLowerCase(Locale.ROOT);

        double baseScore = suggestion.getScore() != null ? suggestion.getScore() : 1.0d;

        // 1. Exact prefix match on primary label
        if (labelLower.startsWith(queryLower)) {
            suggestion.setMatchType(SuggestionMatchType.EXACT_PREFIX);
            // Boost for exact prefix + length penalty (shorter names matching exact prefix are stronger)
            double bonus = 30.0d + (10.0d / Math.max(1, labelLower.length()));
            suggestion.setScore(baseScore + bonus);
            return;
        }

        // 2. Token prefix match on primary label
        String[] tokens = labelLower.split("[\\s\\-_/]+");
        for (String token : tokens) {
            if (token.startsWith(queryLower)) {
                suggestion.setMatchType(SuggestionMatchType.TOKEN_PREFIX);
                double bonus = 20.0d + (5.0d / Math.max(1, labelLower.length()));
                suggestion.setScore(baseScore + bonus);
                return;
            }
        }

        // 3. Partial or secondary match
        suggestion.setMatchType(SuggestionMatchType.PARTIAL_MATCH);
        double bonus = 10.0d;
        if (secondaryLower.startsWith(queryLower)) {
            bonus += 5.0d;
        }
        suggestion.setScore(baseScore + bonus);
    }

    private Comparator<AutocompleteSuggestionDto> buildSuggestionComparator() {
        return Comparator
                .comparingDouble((AutocompleteSuggestionDto s) -> s.getScore() != null ? s.getScore() : 0.0d).reversed()
                .thenComparingInt(s -> domainPriority(s.getDomain()))
                .thenComparing(s -> s.getLabel() != null ? s.getLabel().toLowerCase(Locale.ROOT) : "")
                .thenComparing(s -> s.getCanonicalId() != null ? s.getCanonicalId() : "");
    }

    private int domainPriority(String domain) {
        if (domain == null) return 99;
        return switch (domain.toLowerCase(Locale.ROOT)) {
            case "job" -> 1;
            case "company" -> 2;
            case "candidate" -> 3;
            case "document" -> 4;
            case "content", "recruitment_content" -> 5;
            default -> 99;
        };
    }

    private boolean isOpenSearchActive() {
        return openSearchProperties != null
                && openSearchProperties.isEnabled()
                && openSearchClientProvider != null
                && openSearchClientProvider.getIfAvailable() != null;
    }

    private boolean hasCandidateAccess(SearchPrincipal principal) {
        return authorizationService.hasDomainAccess(SearchEntityType.CANDIDATE, principal);
    }

    private Long resolveEffectiveTenantId(SearchPrincipal principal) {
        return authorizationService.resolveEffectiveTenantId(null, principal);
    }

    private AutocompleteResponse buildEmptyResponse(
            String rawQuery,
            String normQuery,
            List<String> domains,
            long startTime) {

        return AutocompleteResponse.builder()
                .query(rawQuery)
                .normalizedQuery(normQuery)
                .totalSuggestions(0)
                .suggestions(List.of())
                .queriedDomains(domains)
                .executionTimeMs(System.currentTimeMillis() - startTime)
                .build();
    }
}
