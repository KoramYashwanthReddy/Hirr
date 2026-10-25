package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class GlobalSearchController {

    private final SearchService searchService;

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
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        String cat = (category != null && !category.isBlank()) ? category : type;
        String exp = (experienceLevel != null && !experienceLevel.isBlank()) ? experienceLevel : experience;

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

        return ResponseEntity.ok(ApiResponse.success("Search results retrieved successfully", response));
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
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        CategoryResultDto response = searchService.searchJobs(
                searchTerm, location, workMode, employmentType, experienceLevel,
                department, skills, company, companyId, salaryMin, salaryMax,
                easyApply, sort, page, size
        );
        return ResponseEntity.ok(ApiResponse.success("Job search results retrieved successfully", response));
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
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        CategoryResultDto response = searchService.searchCompanies(searchTerm, industry, location, page, size);
        return ResponseEntity.ok(ApiResponse.success("Company search results retrieved successfully", response));
    }

    @GetMapping("/candidates")
    @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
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
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        CategoryResultDto response = searchService.searchCandidates(
                searchTerm, location, skills, minExperience, page, size, principal
        );
        return ResponseEntity.ok(ApiResponse.success("Candidate search results retrieved successfully", response));
    }

    @GetMapping("/facets")
    public ResponseEntity<ApiResponse<FacetResponse>> getFacets(
            @RequestParam(required = false, name = "companyId") Long companyId
    ) {
        FacetResponse response = searchService.getFacets(companyId);
        return ResponseEntity.ok(ApiResponse.success("Search facets retrieved successfully", response));
    }

    @GetMapping("/suggestions")
    public ResponseEntity<ApiResponse<SearchSuggestionsResponse>> getSuggestions(
            @RequestParam(required = false, defaultValue = "", name = "q") String q,
            @RequestParam(required = false, defaultValue = "", name = "query") String query,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        SearchSuggestionsResponse response = searchService.getSuggestions(searchTerm, principal);
        return ResponseEntity.ok(ApiResponse.success("Search suggestions retrieved successfully", response));
    }

    @GetMapping("/recent")
    public ResponseEntity<ApiResponse<List<RecentSearchDto>>> getRecentSearches(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        if (principal == null) {
            return ResponseEntity.ok(ApiResponse.success("Recent searches retrieved", List.of()));
        }
        List<RecentSearchDto> recent = searchService.getRecentSearches(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Recent searches retrieved successfully", recent));
    }

    @PostMapping("/recent")
    public ResponseEntity<ApiResponse<RecentSearchDto>> saveRecentSearch(
            @RequestBody RecentSearchRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        if (principal == null || request == null || request.getQuery() == null || request.getQuery().isBlank()) {
            return ResponseEntity.ok(ApiResponse.success("Search ignored", null));
        }
        RecentSearchDto saved = searchService.saveRecentSearch(principal.getId(), request.getQuery(), request.getCategory());
        return ResponseEntity.ok(ApiResponse.success("Search saved to history", saved));
    }

    @DeleteMapping("/recent")
    public ResponseEntity<ApiResponse<Void>> clearRecentSearches(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        if (principal != null) {
            searchService.clearRecentSearches(principal.getId());
        }
        return ResponseEntity.ok(ApiResponse.success("Recent search history cleared", null));
    }
}
