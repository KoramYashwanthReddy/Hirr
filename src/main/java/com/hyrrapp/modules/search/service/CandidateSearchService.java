package com.hyrrapp.modules.search.service;

import com.hyrrapp.modules.search.dto.CandidateSearchDtos.*;

import java.util.List;

public interface CandidateSearchService {

    CandidateSearchResponse search(
            String query,
            String type,
            int page,
            int size,
            String sort,
            String location,
            String experience,
            String employmentType,
            String workMode,
            Integer salaryMin,
            Integer salaryMax,
            String company,
            String industry
    );

    SearchSuggestionsResponse getSuggestions(String query);

    List<RecentSearchDto> getRecentSearches(Long userId);

    RecentSearchDto saveRecentSearch(Long userId, String query, String category);

    void deleteRecentSearch(Long userId, Long id);

    void clearRecentSearches(Long userId);
}
