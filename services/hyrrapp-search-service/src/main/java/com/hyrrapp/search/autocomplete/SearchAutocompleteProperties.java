package com.hyrrapp.search.autocomplete;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Externalized configuration properties for HUSP Autocomplete and Typeahead (Module 32).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.autocomplete")
public class SearchAutocompleteProperties {

    /**
     * Minimum query character length required to trigger autocomplete retrieval.
     * Queries shorter than this return an empty suggestion list without triggering backend load.
     */
    private int minQueryLength = 2;

    /**
     * Maximum query character length permitted.
     * Queries longer than this are rejected with a validation error to prevent DoS.
     */
    private int maxQueryLength = 100;

    /**
     * Default number of suggestions returned if not explicitly specified.
     */
    private int defaultLimit = 10;

    /**
     * Maximum number of suggestions that can be requested in a single query.
     */
    private int maxLimit = 25;

    /**
     * Whether typeahead caching is enabled.
     */
    private boolean cacheEnabled = false;

    /**
     * Cache TTL in seconds for typeahead responses.
     */
    private int cacheTtlSeconds = 60;

    /**
     * Maximum number of cache entries to retain in memory.
     */
    private int maxCacheEntries = 500;
}

