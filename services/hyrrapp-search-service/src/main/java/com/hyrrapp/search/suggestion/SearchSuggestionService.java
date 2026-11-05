package com.hyrrapp.search.suggestion;

import com.hyrrapp.search.suggestion.SearchSuggestionDtos.*;

import java.util.List;

/**
 * Service interface for HUSP Module 76 — Intelligent Search Suggestions and Query Assistance.
 */
public interface SearchSuggestionService {

    SearchSuggestionResponse getSuggestions(
            String query,
            String category,
            String domain,
            int limit,
            Long userId,
            Long tenantId
    );

    List<SearchSuggestionItemDto> getSkillSuggestions(String query, int limit);

    List<SearchSuggestionItemDto> getJobTitleSuggestions(String query, int limit);

    List<SearchSuggestionItemDto> getLocationSuggestions(String query, int limit);

    List<SearchSuggestionItemDto> getFilterSuggestions(String query, String domain, int limit);

    List<SearchSuggestionItemDto> getRecentQuerySuggestions(String query, int limit, Long userId);

    BooleanAssistanceResponse getBooleanAssistance(BooleanAssistanceRequest request);

    NlpAssistanceResponse getNlpAssistance(NlpAssistanceRequest request);

    ContextualSuggestionResponse getContextualSuggestions(ContextualSuggestionRequest request, Long userId);
}

