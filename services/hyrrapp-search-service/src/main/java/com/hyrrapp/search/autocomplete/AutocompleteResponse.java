package com.hyrrapp.search.autocomplete;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Standard response envelope for HUSP Autocomplete and Typeahead (Module 32).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AutocompleteResponse {

    /**
     * Original raw query text submitted by caller.
     */
    private String query;

    /**
     * Normalized query string used for internal prefix and lexical matching.
     */
    private String normalizedQuery;

    /**
     * Total number of suggestions returned in this response.
     */
    private int totalSuggestions;

    /**
     * Ordered list of suggestion DTOs meeting all visibility, authorization, and quality criteria.
     */
    private List<AutocompleteSuggestionDto> suggestions;

    /**
     * List of search domain codes queried based on user permissions and domain filter.
     */
    private List<String> queriedDomains;

    /**
     * Server-side query execution time in milliseconds.
     */
    private long executionTimeMs;
}
