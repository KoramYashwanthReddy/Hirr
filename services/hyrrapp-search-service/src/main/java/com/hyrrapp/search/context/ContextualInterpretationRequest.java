package com.hyrrapp.search.context;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Request payload for contextual search query interpretation and refinement (Module 64).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContextualInterpretationRequest {

    private String sessionId;
    private String query;
    private SearchEntityType domain;

    @Builder.Default
    private Map<String, String> activeFilters = new HashMap<>();

    @Builder.Default
    private Map<String, String> explicitPreferences = new HashMap<>();

    private Integer page;
    private Integer size;
    private String sort;
}

