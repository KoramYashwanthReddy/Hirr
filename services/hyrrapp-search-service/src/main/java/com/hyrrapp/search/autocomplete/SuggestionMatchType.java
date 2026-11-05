package com.hyrrapp.search.autocomplete;

/**
 * Standard classification of typeahead match quality for HUSP Autocomplete (Module 32).
 */
public enum SuggestionMatchType {

    /**
     * Exact prefix match on the primary display label (e.g. "soft" matches "Software Engineer").
     */
    EXACT_PREFIX,

    /**
     * Prefix match on an individual token within the primary label (e.g. "eng" matches "Software Engineer").
     */
    TOKEN_PREFIX,

    /**
     * Partial substring match or secondary attribute match (e.g. skill, company name, or headline).
     */
    PARTIAL_MATCH
}

