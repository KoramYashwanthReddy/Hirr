package com.hyrrapp.search.history;

import com.hyrrapp.search.dto.PopularSearchDto;
import com.hyrrapp.search.dto.QuerySuggestionsResponse;
import com.hyrrapp.search.dto.RecentSearchDto;

import java.util.List;

/**
 * Service contract for HUSP Search History, Popular Searches, and Query Suggestions (Module 33).
 */
public interface SearchHistoryService {

    /**
     * Records an eligible search submission into personal history and updates popular query aggregations.
     *
     * @param userId   authenticated user identifier
     * @param tenantId trusted tenant identifier (may be null for public searches)
     * @param query    raw search query string
     * @param category search category/domain (e.g. "JOBS", "COMPANIES", "ALL")
     * @return created or updated {@link RecentSearchDto}, or null if ineligible
     */
    RecentSearchDto recordSearch(Long userId, Long tenantId, String query, String category);

    /**
     * Retrieves recent search history for an authenticated user, ordered by most recent first.
     *
     * @param userId authenticated user identifier
     * @param limit  maximum results to return (bounded by configuration)
     * @return bounded list of {@link RecentSearchDto}
     */
    List<RecentSearchDto> getRecentSearches(Long userId, Integer limit);

    /**
     * Deletes a specific search history item belonging to the authenticated user.
     *
     * @param userId    authenticated user identifier
     * @param historyId identifier of the history record to delete
     * @throws com.hyrrapp.common.exception.ResourceNotFoundException if item not found or does not belong to user
     */
    void deleteRecentSearch(Long userId, Long historyId);

    /**
     * Clears all search history for an authenticated user.
     *
     * @param userId authenticated user identifier
     */
    void clearRecentSearches(Long userId);

    /**
     * Retrieves aggregated, privacy-safe popular searches.
     *
     * @param tenantId trusted tenant identifier (if null, global popular queries are returned)
     * @param category optional category filter (e.g. "JOBS", "COMPANIES")
     * @param limit    maximum popular searches to return
     * @return list of {@link PopularSearchDto} meeting privacy thresholds
     */
    List<PopularSearchDto> getPopularSearches(Long tenantId, String category, Integer limit);

    /**
     * Retrieves blended query suggestions derived from personal history and popular query aggregates.
     *
     * @param userId   authenticated user identifier (optional, null for anonymous)
     * @param tenantId trusted tenant identifier (optional)
     * @param prefix   typed search query prefix
     * @param category optional category filter
     * @param limit    maximum suggestions to return
     * @return structured {@link QuerySuggestionsResponse}
     */
    QuerySuggestionsResponse getQuerySuggestions(Long userId, Long tenantId, String prefix, String category, Integer limit);

    /**
     * Prunes expired personal history records exceeding the retention window.
     *
     * @return number of deleted expired records
     */
    int pruneExpiredHistory();
}

