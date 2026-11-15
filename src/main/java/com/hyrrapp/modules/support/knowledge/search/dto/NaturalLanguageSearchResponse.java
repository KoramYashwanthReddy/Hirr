package com.hyrrapp.modules.support.knowledge.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NaturalLanguageSearchResponse {
    private String query;
    private String extractedIntent;
    private boolean aiAssisted;
    private long totalResults;
    private int page;
    private int size;
    private List<SearchResultItemDto> results;
    private long executionTimeMs;
}

