package com.hyrrapp.search.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Typed request contract for POST /api/v1/search (Module 18).
 * Enforces strict separation between public transport inputs and internal OpenSearch query structures.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnifiedSearchRequest {

    /**
     * Required free-text search query (max 200 characters).
     */
    private String query;

    /**
     * Optional list of requested canonical entity types (e.g. ["job", "company"]).
     * Validated against SearchEntityRegistry.
     */
    private List<String> entityTypes;

    /**
     * Optional list of structured filter criteria validated against entity allowlists.
     */
    private List<SearchFilterCriterion> filters;

    /**
     * 0-indexed page number (default: 0, min: 0, max: 500).
     */
    @Builder.Default
    private Integer page = 0;

    /**
     * Page size / result limit per category (default: 20, min: 1, max: 50).
     */
    @Builder.Default
    private Integer size = 20;

    /**
     * Requested sort key (default: "relevance"). Validated against server allowlist.
     */
    @Builder.Default
    private String sort = "relevance";

    /**
     * Optional list of requested public facet keys (e.g. ["workMode", "employmentType", "location"]).
     * Validated against SearchFacetRegistry (max 10).
     */
    private List<String> facets;

    /**
     * Optional tenant context hint. Never trusted to override authenticated server-side SearchPrincipal.
     */
    private Long tenantId;

    /**
     * Optional API contract version requested by the client (default: "v1").
     */
    @Builder.Default
    private String apiVersion = "v1";

    @JsonIgnore
    @Builder.Default
    private Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonAnySetter
    public void captureUnknownField(String key, Object value) {
        if (unknownFields == null) {
            unknownFields = new LinkedHashMap<>();
        }
        unknownFields.put(key, value);
    }
}

