package com.hyrrapp.search.service;

import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.security.SearchPrincipal;

import java.util.List;

public interface SearchService {

    GlobalSearchResponse searchGlobal(
            String query,
            String category,
            String location,
            String workMode,
            String employmentType,
            String experienceLevel,
            Integer salaryMin,
            Integer salaryMax,
            String skills,
            String company,
            int page,
            int size,
            String sort,
            SearchPrincipal principal
    );

    CategoryResultDto searchJobs(
            String query,
            String location,
            String workMode,
            String employmentType,
            String experienceLevel,
            String department,
            String skills,
            String company,
            Long companyId,
            Integer salaryMin,
            Integer salaryMax,
            Boolean easyApply,
            String sort,
            int page,
            int size
    );

    CategoryResultDto searchCompanies(
            String query,
            String industry,
            String location,
            int page,
            int size
    );

    CategoryResultDto searchCandidates(
            String query,
            String location,
            String skills,
            Integer minExperience,
            int page,
            int size,
            SearchPrincipal principal
    );

    FacetResponse getFacets(Long companyId);

    SearchSuggestionsResponse getSuggestions(String query, SearchPrincipal principal);

    List<RecentSearchDto> getRecentSearches(Long userId);

    RecentSearchDto saveRecentSearch(Long userId, String query, String category);

    void clearRecentSearches(Long userId);
}
