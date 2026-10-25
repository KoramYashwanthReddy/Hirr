package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.*;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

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

    @DeleteMapping("/recent")
    public ResponseEntity<ApiResponse<Void>> clearRecentSearches(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (userPrincipal != null) {
            searchService.clearRecentSearches(userPrincipal.getId());
        }

        return ResponseEntity.ok(ApiResponse.success("Recent search history cleared", null));
    }
}
