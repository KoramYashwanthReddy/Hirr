package com.hyrrapp.search.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchSuggestionsResponse {
    private String query;
    private Map<String, List<?>> suggestions;
}
