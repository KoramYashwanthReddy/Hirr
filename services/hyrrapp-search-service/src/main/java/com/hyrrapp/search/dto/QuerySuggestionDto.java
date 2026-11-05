package com.hyrrapp.search.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * Suggested search query term derived from approved sources (Module 33).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class QuerySuggestionDto {

    /**
     * Suggested query text string.
     */
    private String query;

    /**
     * Provenance source: "RECENT" (personal search history) or "POPULAR" (aggregated popular queries).
     */
    private String source;

    /**
     * Associated search category or domain (e.g. "JOBS", "COMPANIES", "ALL").
     */
    private String category;

    /**
     * Relative scoring/ranking weight for deterministic ordering.
     */
    private Double score;
}

