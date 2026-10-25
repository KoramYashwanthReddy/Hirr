package com.hyrrapp.modules.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Autocomplete suggestion token for search input.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchSuggestionDto {

    /**
     * Suggestion display text (e.g. "Java Developer").
     */
    private String text;

    /**
     * Category of suggestion: TITLE, SKILL, COMPANY, LOCATION.
     */
    private String type;

    /**
     * Matched prefix highlight representation.
     */
    private String highlight;

    /**
     * Optional number of active postings matching this suggestion.
     */
    private long count;
}
