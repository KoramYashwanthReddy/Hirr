package com.hyrrapp.search.history;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Externalized configuration properties for HUSP Search History, Popular Searches,
 * and Query Suggestions (Module 33).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.history")
public class SearchHistoryProperties {

    /**
     * Maximum number of recent search history entries retained per authenticated user.
     */
    private int maxEntriesPerUser = 20;

    /**
     * Minimum query character length eligible for search history recording and suggestion generation.
     */
    private int minQueryLength = 2;

    /**
     * Maximum query character length permitted for search history recording.
     */
    private int maxQueryLength = 100;

    /**
     * Retention period in days for personal search history before automatic pruning.
     */
    private int retentionDays = 30;

    /**
     * Minimum aggregated search count required for a query to be eligible for popular search inclusion.
     */
    private int minSearchCount = 2;

    /**
     * Minimum distinct users required to search a query before exposing it as popular (privacy threshold).
     */
    private int minUniqueUsers = 2;

    /**
     * Default maximum number of popular search results returned.
     */
    private int popularLimit = 10;

    /**
     * Default maximum number of query suggestions returned.
     */
    private int suggestionsDefaultLimit = 10;

    /**
     * Maximum upper bound on requested query suggestions.
     */
    private int suggestionsMaxLimit = 25;

    /**
     * Whether in-memory caching is enabled for popular queries and suggestions.
     */
    private boolean cacheEnabled = false;

    /**
     * Cache time-to-live in seconds.
     */
    private int cacheTtlSeconds = 60;

    /**
     * Maximum entries in memory cache before eviction.
     */
    private int maxCacheEntries = 500;
}

