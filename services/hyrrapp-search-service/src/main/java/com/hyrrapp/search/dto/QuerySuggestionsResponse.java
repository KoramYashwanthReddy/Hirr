package com.hyrrapp.search.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.util.List;

/**
 * Standard envelope for blended query suggestions (Module 33).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class QuerySuggestionsResponse {
    private String query;
    private int totalSuggestions;
    private List<QuerySuggestionDto> suggestions;
    private long executionTimeMs;
}

