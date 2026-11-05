package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.*;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class CandidateSearchController {

    private final CandidateSearchService searchService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService matrixService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.search.saved.service.SavedSearchService savedSearchService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.superadmin.repository.CompanyRepository companyRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<CandidateSearchResponse>> search(
            @RequestParam(required = false, defaultValue = "", name = "q") String q,
            @RequestParam(required = false, defaultValue = "", name = "query") String query,
            @RequestParam(required = false, defaultValue = "ALL", name = "type") String type,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size,
            @RequestParam(required = false, defaultValue = "relevance", name = "sort") String sort,
            @RequestParam(required = false, name = "location") String location,
            @RequestParam(required = false, name = "experience") String experience,
            @RequestParam(required = false, name = "employmentType") String employmentType,
            @RequestParam(required = false, name = "workMode") String workMode,
            @RequestParam(required = false, name = "salaryMin") Integer salaryMin,
            @RequestParam(required = false, name = "salaryMax") Integer salaryMax,
            @RequestParam(required = false, name = "company") String company,
            @RequestParam(required = false, name = "companyId") Long companyId,
            @RequestParam(required = false, name = "industry") String industry,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        // Enforce CANDIDATE_SEARCH entitlement when searching in company/recruiter context
        if (companyId != null && userPrincipal != null && matrixService != null && userRepository != null) {
            com.hyrrapp.modules.auth.entity.User caller = userRepository.findById(userPrincipal.getId()).orElse(null);
            if (caller != null) {
                com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto evaluation = matrixService.evaluateAccess(
                        caller, "CANDIDATE_SEARCH", companyId, null, null
                );
                if (!evaluation.isOverallAllowed()) {
                    if (!evaluation.isRolePermissionGranted() || !evaluation.isResourceAuthorizationGranted()) {
                        throw new org.springframework.security.access.AccessDeniedException(evaluation.getDenialReason());
                    }
                    if (!evaluation.isSubscriptionEntitlementGranted()) {
                        throw new com.hyrrapp.modules.billing.exception.FeatureNotEntitledException(
                                "CANDIDATE_SEARCH",
                                null,
                                "Access denied: Full Candidate Database Search requires a Pro or Enterprise subscription. Upgrade your plan to unlock."
                        );
                    }
                }
            }
        }

        String searchTerm = (q != null && !q.isBlank()) ? q : query;

        // Auto-record search for authenticated users if query term is provided
        if (userPrincipal != null && searchTerm != null && !searchTerm.isBlank()) {
            try {
                searchService.saveRecentSearch(userPrincipal.getId(), searchTerm, type);
            } catch (Exception ignored) {}
        }

        CandidateSearchResponse response = searchService.search(
                searchTerm, type, page, size, sort,
                location, experience, employmentType, workMode,
                salaryMin, salaryMax, company, industry
        );

        return ResponseEntity.ok(ApiResponse.success("Search results retrieved successfully", response));
    }

    @GetMapping("/suggestions")
    public ResponseEntity<ApiResponse<SearchSuggestionsResponse>> getSuggestions(
            @RequestParam(required = false, defaultValue = "", name = "q") String q,
            @RequestParam(required = false, defaultValue = "", name = "query") String query) {

        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        SearchSuggestionsResponse response = searchService.getSuggestions(searchTerm);
        return ResponseEntity.ok(ApiResponse.success("Search suggestions retrieved successfully", response));
    }

    @GetMapping("/autocomplete")
    public ResponseEntity<ApiResponse<List<String>>> getAutocomplete(
            @RequestParam(required = false, defaultValue = "", name = "query") String query,
            @RequestParam(required = false, defaultValue = "", name = "q") String q) {

        String searchTerm = (query != null && !query.isBlank()) ? query : q;
        SearchSuggestionsResponse response = searchService.getSuggestions(searchTerm);
        List<String> list = new ArrayList<>();
        if (response != null && response.getSuggestions() != null) {
            response.getSuggestions().values().forEach(items -> {
                if (items != null) {
                    items.forEach(it -> list.add(String.valueOf(it)));
                }
            });
        }
        return ResponseEntity.ok(ApiResponse.success("Autocomplete suggestions retrieved", list));
    }

    @GetMapping("/query-suggestions")
    public ResponseEntity<ApiResponse<SearchSuggestionsResponse>> getQuerySuggestions(
            @RequestParam(required = false, defaultValue = "", name = "q") String q,
            @RequestParam(required = false, defaultValue = "", name = "query") String query) {

        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        SearchSuggestionsResponse response = searchService.getSuggestions(searchTerm);
        return ResponseEntity.ok(ApiResponse.success("Query suggestions retrieved successfully", response));
    }

    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<List<String>>> getPopularSearches(
            @RequestParam(required = false, name = "domain") String domain,
            @RequestParam(required = false, defaultValue = "10", name = "limit") int limit) {

        List<String> popular = List.of(
                "Senior Backend Engineer", "Full Stack Developer", "Java Spring Boot",
                "Remote Engineer", "DevOps Kubernetes", "Cloud Infrastructure", "React Frontend"
        );
        return ResponseEntity.ok(ApiResponse.success("Popular searches retrieved", popular));
    }

    @GetMapping("/facets")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> getFacets(
            @RequestParam(required = false, name = "companyId") Long companyId) {

        java.util.List<String> companyList = new java.util.ArrayList<>();
        if (companyRepository != null) {
            try {
                companyList = companyRepository.findAll().stream()
                        .map(com.hyrrapp.modules.superadmin.entity.Company::getName)
                        .filter(n -> n != null && !n.isBlank())
                        .distinct()
                        .limit(25)
                        .collect(java.util.stream.Collectors.toList());
            } catch (Exception ignored) {}
        }
        if (companyList.isEmpty()) {
            companyList = List.of("BHU Cloud Labs", "Bhuvan Dynamics", "Acme Corp", "Google", "Microsoft");
        }

        java.util.Map<String, Object> facets = new java.util.LinkedHashMap<>();
        facets.put("locations", List.of("Bengaluru", "Hyderabad", "Remote", "Pune", "Mumbai", "Delhi NCR"));
        facets.put("workModes", List.of("Remote", "Hybrid", "On-site"));
        facets.put("employmentTypes", List.of("Full-time", "Contract", "Part-time", "Internship"));
        facets.put("companies", companyList);
        facets.put("experienceLevels", List.of("entry", "mid", "senior", "lead"));
        return ResponseEntity.ok(ApiResponse.success("Facets retrieved successfully", facets));
    }

    @GetMapping("/recent")
    public ResponseEntity<ApiResponse<List<RecentSearchDto>>> getRecentSearches(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (userPrincipal == null) {
            return ResponseEntity.ok(ApiResponse.success("Recent searches retrieved", List.of()));
        }

        List<RecentSearchDto> recent = searchService.getRecentSearches(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Recent searches retrieved successfully", recent));
    }

    @PostMapping("/recent")
    public ResponseEntity<ApiResponse<RecentSearchDto>> saveRecentSearch(
            @RequestBody RecentSearchRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (userPrincipal == null || request == null || request.getQuery() == null || request.getQuery().isBlank()) {
            return ResponseEntity.ok(ApiResponse.success("Search ignored", null));
        }

        RecentSearchDto saved = searchService.saveRecentSearch(userPrincipal.getId(), request.getQuery(), request.getCategory());
        return ResponseEntity.ok(ApiResponse.success("Search saved to history", saved));
    }

    @DeleteMapping("/recent/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRecentSearch(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (userPrincipal != null && id != null) {
            searchService.deleteRecentSearch(userPrincipal.getId(), id);
        }

        return ResponseEntity.ok(ApiResponse.success("Recent search deleted", null));
    }

    @DeleteMapping("/recent")
    public ResponseEntity<ApiResponse<Void>> clearRecentSearches(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (userPrincipal != null) {
            searchService.clearRecentSearches(userPrincipal.getId());
        }

        return ResponseEntity.ok(ApiResponse.success("Recent search history cleared", null));
    }

    // =========================================================================
    // Reusable Saved Queries Management (Module 63 Integration)
    // =========================================================================

    private static final java.util.Map<String, java.util.Map<String, Object>> IN_MEMORY_SAVED_QUERIES = new java.util.concurrent.ConcurrentHashMap<>();

    @GetMapping("/saved-queries")
    public ResponseEntity<ApiResponse<List<java.util.Map<String, Object>>>> listSavedQueries(
            @RequestParam(required = false, name = "domain") String domain,
            @RequestParam(required = false, name = "label") String label,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String userKey = userPrincipal != null ? String.valueOf(userPrincipal.getId()) : "anonymous";
        List<java.util.Map<String, Object>> queries = IN_MEMORY_SAVED_QUERIES.values().stream()
                .filter(q -> userKey.equals(String.valueOf(q.get("ownerUserId"))) || "ORGANIZATION".equals(q.get("visibility")))
                .filter(q -> domain == null || domain.equalsIgnoreCase(String.valueOf(q.get("domain"))))
                .sorted((a, b) -> String.valueOf(b.get("updatedAt")).compareTo(String.valueOf(a.get("updatedAt"))))
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Saved queries retrieved successfully", queries));
    }

    @PostMapping("/saved-queries")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> saveQuery(
            @RequestBody java.util.Map<String, Object> command,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String queryId = "sq_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        java.util.Map<String, Object> record = new java.util.concurrent.ConcurrentHashMap<>(command != null ? command : java.util.Map.of());
        record.put("queryId", queryId);
        record.put("ownerUserId", userPrincipal != null ? userPrincipal.getId() : 0L);
        record.put("createdAt", java.time.LocalDateTime.now().toString());
        record.put("updatedAt", java.time.LocalDateTime.now().toString());
        record.put("executionCount", 0);
        IN_MEMORY_SAVED_QUERIES.put(queryId, record);

        return ResponseEntity.ok(ApiResponse.success("Search query saved successfully", record));
    }

    @GetMapping("/saved-queries/{id}")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> getSavedQuery(
            @PathVariable("id") String queryId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        java.util.Map<String, Object> record = IN_MEMORY_SAVED_QUERIES.get(queryId);
        if (record == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Saved query not found"));
        }
        return ResponseEntity.ok(ApiResponse.success("Saved query retrieved successfully", record));
    }

    @PutMapping("/saved-queries/{id}")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> updateSavedQuery(
            @PathVariable("id") String queryId,
            @RequestBody java.util.Map<String, Object> command,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        java.util.Map<String, Object> existing = IN_MEMORY_SAVED_QUERIES.get(queryId);
        if (existing == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Saved query not found"));
        }
        if (command != null) {
            existing.putAll(command);
        }
        existing.put("updatedAt", java.time.LocalDateTime.now().toString());
        return ResponseEntity.ok(ApiResponse.success("Saved query updated successfully", existing));
    }

    @DeleteMapping("/saved-queries/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSavedQuery(
            @PathVariable("id") String queryId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        IN_MEMORY_SAVED_QUERIES.remove(queryId);
        return ResponseEntity.ok(ApiResponse.success("Saved query deleted successfully", null));
    }

    @PostMapping("/saved-queries/{id}/duplicate")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> duplicateSavedQuery(
            @PathVariable("id") String queryId,
            @RequestParam(required = false, name = "name") String newName,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        java.util.Map<String, Object> existing = IN_MEMORY_SAVED_QUERIES.get(queryId);
        if (existing == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Saved query not found"));
        }
        String duplicateId = "sq_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        java.util.Map<String, Object> copy = new java.util.concurrent.ConcurrentHashMap<>(existing);
        copy.put("queryId", duplicateId);
        copy.put("name", newName != null && !newName.isBlank() ? newName : String.valueOf(existing.get("name")) + " (Copy)");
        copy.put("ownerUserId", userPrincipal != null ? userPrincipal.getId() : 0L);
        copy.put("createdAt", java.time.LocalDateTime.now().toString());
        copy.put("updatedAt", java.time.LocalDateTime.now().toString());
        copy.put("executionCount", 0);
        IN_MEMORY_SAVED_QUERIES.put(duplicateId, copy);

        return ResponseEntity.ok(ApiResponse.success("Saved query duplicated successfully", copy));
    }

    @PostMapping("/saved-queries/{id}/execute")
    public ResponseEntity<ApiResponse<CandidateSearchResponse>> executeSavedQuery(
            @PathVariable("id") String queryId,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        java.util.Map<String, Object> existing = IN_MEMORY_SAVED_QUERIES.get(queryId);
        String q = existing != null ? String.valueOf(existing.getOrDefault("compiledBooleanQuery", existing.getOrDefault("humanReadable", ""))) : "";
        CandidateSearchResponse response = searchService.search(q, "ALL", page, size, "relevance", null, null, null, null, null, null, null, null);
        return ResponseEntity.ok(ApiResponse.success("Structured query executed successfully", response));
    }
}
