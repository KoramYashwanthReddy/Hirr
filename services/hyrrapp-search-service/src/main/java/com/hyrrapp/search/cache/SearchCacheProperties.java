package com.hyrrapp.search.cache;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Externalized configuration properties for HUSP search caching and invalidation (Module 43).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.cache")
public class SearchCacheProperties {

    /**
     * Master toggle for search caching.
     */
    private boolean enabled = true;

    /**
     * Whether distributed Redis (L2) caching is enabled.
     * When false or unavailable, the engine falls back gracefully to local L1 in-memory caching.
     */
    private boolean redisEnabled = false;

    /**
     * Default time-to-live for cached search results in seconds.
     */
    private int defaultTtlSeconds = 300;

    /**
     * Time-to-live for autocomplete typeahead suggestions in seconds.
     */
    private int autocompleteTtlSeconds = 60;

    /**
     * Time-to-live for facet aggregations in seconds.
     */
    private int facetsTtlSeconds = 600;

    /**
     * Maximum capacity for L1 in-memory cache entries before LRU eviction.
     */
    private int maxL1Entries = 1000;

    /**
     * Canonical key prefix in cache storage.
     */
    private String keyPrefix = "hyrrapp:search:";

    /**
     * Bounded Redis operation timeout in milliseconds.
     */
    private int redisTimeoutMs = 1500;
}

