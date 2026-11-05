package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.api.UnifiedSearchExecutionPort;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.api.UnifiedSearchRequestValidator;
import com.hyrrapp.search.api.UnifiedSearchResponse;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.cache.SearchCacheKeyBuilder;
import com.hyrrapp.search.cache.SearchCacheProperties;

@Slf4j
@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class GlobalSearchController {

    private final SearchService searchService;
    private final com.hyrrapp.search.history.SearchHistoryService searchHistoryService;
    private final UnifiedSearchRequestValidator requestValidator;
    private final UnifiedSearchExecutionPort executionPort;
    private final SearchAuthorizationService searchAuthorizationService;
    private final ObjectProvider<SearchCacheService> cacheServiceProvider;
    private final ObjectProvider<SearchCacheKeyBuilder> keyBuilderProvider;
    private final ObjectProvider<SearchCacheProperties> cachePropertiesProvider;
    private final ObjectProvider<com.hyrrapp.search.observability.SearchOperationMetrics> metricsProvider;

    private String resolveAuthTier(SearchPrincipal principal) {
        if (principal == null) {
            return "public";
        }
        SearchCacheKeyBuilder keyBuilder = keyBuilderProvider != null ? keyBuilderProvider.getIfAvailable() : null;
        if (keyBuilder != null) {
            return keyBuilder.resolveAuthTier(principal).toLowerCase(java.util.Locale.ROOT);
        }
        if (searchAuthorizationService != null) {
            if (searchAuthorizationService.isPlatformAdmin(principal)) {
                return "admin";
            }
            if (searchAuthorizationService.isRecruiterOrAdmin(principal)) {
                return "recruiter";
            }
        }
        return "user";
    }

    private void recordSearchMetric(String domain, String status, String authTier, long startNanos) {
        com.hyrrapp.search.observability.SearchOperationMetrics metrics =
                metricsProvider != null ? metricsProvider.getIfAvailable() : null;
        if (metrics != null) {
            long duration = System.nanoTime() - startNanos;
            metrics.recordSearchRequest(domain, status, authTier, duration);
        }
    }

    /**
     * Module 18: Unified Search API Boundary (POST /api/v1/search).
     * Validates structured search requests against canonical entity and filter allowlists,
     * enforces server-side tenant context, and delegates to the execution boundary.
     */
    @PostMapping
    public ResponseEntity<ApiResponse<UnifiedSearchResponse>> executeUnifiedSearch(
            @RequestBody(required = false) UnifiedSearchRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        long startNanos = System.nanoTime();
        String authTier = resolveAuthTier(principal);
        String domain = "all";
        try {
            ValidatedSearchCriteria criteria = requestValidator.validate(request, principal);
            if (criteria.getEntityTypes() != null && criteria.getEntityTypes().size() == 1) {
                domain = criteria.getEntityTypes().get(0).getCode();
            }
            UnifiedSearchResponse response = executionPort.execute(criteria);

            // Module 33: Record eligible search submission into history & popular aggregations
            if (principal != null && criteria.getSanitizedQuery() != null && !criteria.getSanitizedQuery().isBlank()) {
                try {
                    String cat = (criteria.getEntityTypes() != null && criteria.getEntityTypes().size() == 1)
                            ? criteria.getEntityTypes().get(0).getCode().toUpperCase()
                            : "ALL";
                    searchHistoryService.recordSearch(principal.getId(), principal.getCompanyId(), criteria.getSanitizedQuery(), cat);
                } catch (Exception ex) {
                    log.debug("Non-blocking search history recording suppressed error: {}", ex.getMessage());
                }
            }

            boolean empty = response == null || response.getTotalCount() == null || response.getTotalCount() == 0L;
            recordSearchMetric(domain, empty ? "empty" : "success", authTier, startNanos);
            return ResponseEntity.ok(ApiResponse.success("Search results retrieved successfully", response));
        } catch (Exception ex) {
            recordSearchMetric(domain, "error", authTier, startNanos);
            throw ex;
        }
    }

    @GetMapping
    public ResponseEntity<ApiResponse<GlobalSearchResponse>> search(
            @RequestParam(required = false, name = "q") String q,
            @RequestParam(required = false, name = "query") String query,
            @RequestParam(required = false, name = "type") String type,
            @RequestParam(required = false, name = "category") String category,
            @RequestParam(required = false, name = "location") String location,
            @RequestParam(required = false, name = "workMode") String workMode,
            @RequestParam(required = false, name = "employmentType") String employmentType,
            @RequestParam(required = false, name = "experience") String experience,
            @RequestParam(required = false, name = "experienceLevel") String experienceLevel,
            @RequestParam(required = false, name = "salaryMin") Integer salaryMin,
            @RequestParam(required = false, name = "salaryMax") Integer salaryMax,
            @RequestParam(required = false, name = "skills") String skills,
            @RequestParam(required = false, name = "company") String company,
            @RequestParam(required = false, defaultValue = "relevance", name = "sort") String sort,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        long startNanos = System.nanoTime();
        String authTier = resolveAuthTier(principal);
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        String cat = (category != null && !category.isBlank()) ? category : type;
        String domain = (cat != null && !cat.isBlank()) ? cat : "all";
        String exp = (experienceLevel != null && !experienceLevel.isBlank()) ? experienceLevel : experience;

        try {
            if (principal != null && searchTerm != null && !searchTerm.isBlank()) {
                try {
                    searchService.saveRecentSearch(principal.getId(), searchTerm, cat);
                } catch (Exception ignored) {
                }
            }

            GlobalSearchResponse response = searchService.searchGlobal(
                    searchTerm, cat, location, workMode, employmentType,
                    exp, salaryMin, salaryMax, skills, company,
                    page, size, sort, principal
            );

            boolean empty = response == null || response.getTotalCount() == 0L;
            recordSearchMetric(domain, empty ? "empty" : "success", authTier, startNanos);
            return ResponseEntity.ok(ApiResponse.success("Search results retrieved successfully", response));
        } catch (Exception ex) {
            recordSearchMetric(domain, "error", authTier, startNanos);
            throw ex;
        }
    }

    @GetMapping("/jobs")
    public ResponseEntity<ApiResponse<CategoryResultDto>> searchJobs(
            @RequestParam(required = false, name = "q") String q,
            @RequestParam(required = false, name = "query") String query,
            @RequestParam(required = false, name = "location") String location,
            @RequestParam(required = false, name = "workMode") String workMode,
            @RequestParam(required = false, name = "employmentType") String employmentType,
            @RequestParam(required = false, name = "experienceLevel") String experienceLevel,
            @RequestParam(required = false, name = "department") String department,
            @RequestParam(required = false, name = "skills") String skills,
            @RequestParam(required = false, name = "company") String company,
            @RequestParam(required = false, name = "companyId") Long companyId,
            @RequestParam(required = false, name = "salaryMin") Integer salaryMin,
            @RequestParam(required = false, name = "salaryMax") Integer salaryMax,
            @RequestParam(required = false, name = "easyApply") Boolean easyApply,
            @RequestParam(required = false, defaultValue = "relevance", name = "sort") String sort,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size
    ) {
        long startNanos = System.nanoTime();
        try {
            String searchTerm = (q != null && !q.isBlank()) ? q : query;
            CategoryResultDto response = searchService.searchJobs(
                    searchTerm, location, workMode, employmentType, experienceLevel,
                    department, skills, company, companyId, salaryMin, salaryMax,
                    easyApply, sort, page, size
            );
            boolean empty = response == null || response.getTotal() == 0L;
            recordSearchMetric("job", empty ? "empty" : "success", "public", startNanos);
            return ResponseEntity.ok(ApiResponse.success("Job search results retrieved successfully", response));
        } catch (Exception ex) {
            recordSearchMetric("job", "error", "public", startNanos);
            throw ex;
        }
    }

    @GetMapping("/companies")
    public ResponseEntity<ApiResponse<CategoryResultDto>> searchCompanies(
            @RequestParam(required = false, name = "q") String q,
            @RequestParam(required = false, name = "query") String query,
            @RequestParam(required = false, name = "industry") String industry,
            @RequestParam(required = false, name = "location") String location,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size
    ) {
        long startNanos = System.nanoTime();
        try {
            String searchTerm = (q != null && !q.isBlank()) ? q : query;
            CategoryResultDto response = searchService.searchCompanies(searchTerm, industry, location, page, size);
            boolean empty = response == null || response.getTotal() == 0L;
            recordSearchMetric("company", empty ? "empty" : "success", "public", startNanos);
            return ResponseEntity.ok(ApiResponse.success("Company search results retrieved successfully", response));
        } catch (Exception ex) {
            recordSearchMetric("company", "error", "public", startNanos);
            throw ex;
        }
    }

    @GetMapping("/candidates")
    @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<CategoryResultDto>> searchCandidates(
            @RequestParam(required = false, name = "q") String q,
            @RequestParam(required = false, name = "query") String query,
            @RequestParam(required = false, name = "location") String location,
            @RequestParam(required = false, name = "skills") String skills,
            @RequestParam(required = false, name = "minExperience") Integer minExperience,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        long startNanos = System.nanoTime();
        String authTier = resolveAuthTier(principal);
        try {
            String searchTerm = (q != null && !q.isBlank()) ? q : query;
            CategoryResultDto response = searchService.searchCandidates(
                    searchTerm, location, skills, minExperience, page, size, principal
            );
            boolean empty = response == null || response.getTotal() == 0L;
            recordSearchMetric("candidate", empty ? "empty" : "success", authTier, startNanos);
            return ResponseEntity.ok(ApiResponse.success("Candidate search results retrieved successfully", response));
        } catch (Exception ex) {
            recordSearchMetric("candidate", "error", authTier, startNanos);
            throw ex;
        }
    }

    @GetMapping("/facets")
    public ResponseEntity<ApiResponse<FacetResponse>> getFacets(
            @RequestParam(required = false, name = "companyId") Long companyId,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        long startNanos = System.nanoTime();
        String authTier = resolveAuthTier(principal);
        try {
            if (companyId != null) {
                searchAuthorizationService.assertFacetAccess(companyId, principal);
            }

            SearchCacheService cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
            SearchCacheKeyBuilder keyBuilder = keyBuilderProvider != null ? keyBuilderProvider.getIfAvailable() : null;
            SearchCacheProperties cacheProps = cachePropertiesProvider != null ? cachePropertiesProvider.getIfAvailable() : null;

            String cacheKey = (cacheService != null && keyBuilder != null)
                    ? keyBuilder.buildFacetKey(companyId, authTier)
                    : null;

            if (cacheService != null && cacheKey != null) {
                java.util.Optional<FacetResponse> cached = cacheService.get(cacheKey, FacetResponse.class, companyId, authTier);
                if (cached.isPresent()) {
                    recordSearchMetric("facet", "success", authTier, startNanos);
                    return ResponseEntity.ok(ApiResponse.success("Search facets retrieved successfully (cached)", cached.get()));
                }
            }

            FacetResponse response = searchService.getFacets(companyId);

            if (cacheService != null && cacheKey != null && response != null) {
                long ttl = (cacheProps != null) ? cacheProps.getFacetsTtlSeconds() : 600L;
                cacheService.put(cacheKey, response, ttl, companyId, authTier);
            }

            recordSearchMetric("facet", "success", authTier, startNanos);
            return ResponseEntity.ok(ApiResponse.success("Search facets retrieved successfully", response));
        } catch (Exception ex) {
            recordSearchMetric("facet", "error", authTier, startNanos);
            throw ex;
        }
    }

    @GetMapping("/suggestions")
    public ResponseEntity<ApiResponse<SearchSuggestionsResponse>> getSuggestions(
            @RequestParam(required = false, defaultValue = "", name = "q") String q,
            @RequestParam(required = false, defaultValue = "", name = "query") String query,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        long startNanos = System.nanoTime();
        String authTier = resolveAuthTier(principal);
        try {
            String searchTerm = (q != null && !q.isBlank()) ? q : query;
            SearchSuggestionsResponse response = searchService.getSuggestions(searchTerm, principal);
            recordSearchMetric("suggestion", "success", authTier, startNanos);
            return ResponseEntity.ok(ApiResponse.success("Search suggestions retrieved successfully", response));
        } catch (Exception ex) {
            recordSearchMetric("suggestion", "error", authTier, startNanos);
            throw ex;
        }
    }

    @GetMapping("/recent")
    public ResponseEntity<ApiResponse<List<RecentSearchDto>>> getRecentSearches(
            @RequestParam(required = false, name = "limit") Integer limit,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        searchAuthorizationService.assertAuthenticated(principal, "retrieve recent searches");
        List<RecentSearchDto> recent = searchHistoryService.getRecentSearches(principal.getId(), limit);
        return ResponseEntity.ok(ApiResponse.success("Recent searches retrieved successfully", recent));
    }

    @PostMapping("/recent")
    public ResponseEntity<ApiResponse<RecentSearchDto>> saveRecentSearch(
            @RequestBody RecentSearchRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        searchAuthorizationService.assertAuthenticated(principal, "save recent search");
        if (request == null || request.getQuery() == null || request.getQuery().isBlank()) {
            return ResponseEntity.ok(ApiResponse.success("Search ignored", null));
        }
        RecentSearchDto saved = searchHistoryService.recordSearch(
                principal.getId(), principal.getCompanyId(), request.getQuery(), request.getCategory());
        return ResponseEntity.ok(ApiResponse.success("Search saved to history", saved));
    }

    @DeleteMapping("/recent/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRecentSearch(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        if (principal == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("UNAUTHORIZED", "Authentication required to delete search history"));
        }
        searchHistoryService.deleteRecentSearch(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.success("Search history item deleted successfully", null));
    }

    @DeleteMapping("/recent")
    public ResponseEntity<ApiResponse<Void>> clearRecentSearches(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        searchAuthorizationService.assertAuthenticated(principal, "clear recent search history");
        searchHistoryService.clearRecentSearches(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Recent search history cleared", null));
    }

    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<List<PopularSearchDto>>> getPopularSearches(
            @RequestParam(required = false, name = "category") String category,
            @RequestParam(required = false, name = "limit") Integer limit,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        Long tenantId = principal != null ? principal.getCompanyId() : null;
        List<PopularSearchDto> popular = searchHistoryService.getPopularSearches(tenantId, category, limit);
        return ResponseEntity.ok(ApiResponse.success("Popular searches retrieved successfully", popular));
    }

    @GetMapping("/query-suggestions")
    public ResponseEntity<ApiResponse<QuerySuggestionsResponse>> getQuerySuggestions(
            @RequestParam(required = false, defaultValue = "", name = "q") String q,
            @RequestParam(required = false, defaultValue = "", name = "query") String query,
            @RequestParam(required = false, name = "category") String category,
            @RequestParam(required = false, name = "limit") Integer limit,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        Long userId = principal != null ? principal.getId() : null;
        Long tenantId = principal != null ? principal.getCompanyId() : null;
        QuerySuggestionsResponse response = searchHistoryService.getQuerySuggestions(userId, tenantId, searchTerm, category, limit);
        return ResponseEntity.ok(ApiResponse.success("Query suggestions retrieved successfully", response));
    }
}
