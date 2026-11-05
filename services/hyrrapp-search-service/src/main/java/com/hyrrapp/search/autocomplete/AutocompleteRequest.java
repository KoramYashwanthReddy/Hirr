package com.hyrrapp.search.autocomplete;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Validated request parameters for programmatic autocomplete queries (Module 32).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutocompleteRequest {

    /**
     * Raw query text (prefix or partial word typed by user).
     */
    private String query;

    /**
     * Optional target domain filter (e.g. "job", "company", "candidate", "document").
     */
    private String domain;

    /**
     * Maximum number of suggestions to return (bounded between 1 and 25).
     */
    @Builder.Default
    private Integer limit = 10;
}

