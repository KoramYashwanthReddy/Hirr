package com.hyrrapp.modules.search.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.dto.JobSearchSuggestionDto;

import java.util.List;

/**
 * Service contract for job discovery, search queries, multi-facet filtering,
 * relevance ranking, autocomplete suggestions, and saved-job continuity.
 */
public interface JobSearchService {

    /**
     * Executes structured or full-text job search with filtering and deterministic relevance ranking.
     */
    PageResponse<JobSearchResultDto> searchJobs(JobSearchCriteria criteria, Long currentUserId);

    /**
     * Retrieves aggregated filter facets (workplaces, experience levels, departments, locations, skills).
     */
    JobSearchFilterSummaryDto getFilterSummary(Long companyId);

    /**
     * Provides autocomplete suggestions for search input.
     */
    List<JobSearchSuggestionDto> getSuggestions(String query, int limit);

    /**
     * Retrieves a single job posting by ID, decorated with user bookmark/application state.
     */
    JobSearchResultDto getJobById(Long jobId, Long currentUserId);

    /**
     * Bookmarks a job for the authenticated candidate.
     */
    boolean saveJob(Long jobId, Long userId);

    /**
     * Removes a job bookmark for the authenticated candidate.
     */
    boolean unsaveJob(Long jobId, Long userId);

    /**
     * Retrieves all saved/bookmarked jobs for the authenticated candidate.
     */
    PageResponse<JobSearchResultDto> getSavedJobs(Long userId, int page, int size);

    /**
     * Clears cached search aggregates when job postings are modified.
     */
    void evictSearchCache();
}
