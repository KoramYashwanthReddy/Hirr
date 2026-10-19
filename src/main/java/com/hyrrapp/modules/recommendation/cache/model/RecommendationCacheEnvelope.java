package com.hyrrapp.modules.recommendation.cache.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Versioned cache envelope providing serialization schema safety, metadata propagation,
 * and ranking/experiment context tracking for cached recommendation data.
 *
 * @param <T> Cached payload type
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecommendationCacheEnvelope<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String CURRENT_SCHEMA_VERSION = "v1.0";

    /** Schema version for forward/backward compatibility */
    @Builder.Default
    private String schemaVersion = CURRENT_SCHEMA_VERSION;

    /** Recommendation category (e.g., JOBS, SIMILAR_JOBS, CANDIDATES) */
    private String category;

    /** Cache key identifier */
    private String cacheKey;

    /** Timestamp when the payload was cached (epoch milliseconds) */
    private long cachedAtEpochMs;

    /** Configured time-to-live in seconds at the time of caching */
    private long ttlSeconds;

    /** Ranking configuration version active when computed */
    private String rankingVersion;

    /** Experiment variant tag active when computed */
    private String experimentVariant;

    /** Indicates whether this entry represents a negative/empty result cache */
    private boolean emptyResult;

    /** Actual cached payload data */
    private T data;

    /**
     * Checks if the cached envelope has expired based on cachedAtEpochMs and ttlSeconds.
     */
    @JsonIgnore
    public boolean isExpired() {
        if (ttlSeconds <= 0) return false;
        long now = System.currentTimeMillis();
        return now > (cachedAtEpochMs + (ttlSeconds * 1000L));
    }

    /**
     * Factory method for creating an envelope with data.
     */
    public static <T> RecommendationCacheEnvelope<T> of(
            String category,
            String cacheKey,
            T data,
            long ttlSeconds,
            String rankingVersion,
            String experimentVariant) {

        return RecommendationCacheEnvelope.<T>builder()
                .schemaVersion(CURRENT_SCHEMA_VERSION)
                .category(category)
                .cacheKey(cacheKey)
                .cachedAtEpochMs(System.currentTimeMillis())
                .ttlSeconds(ttlSeconds)
                .rankingVersion(rankingVersion)
                .experimentVariant(experimentVariant)
                .emptyResult(false)
                .data(data)
                .build();
    }

    /**
     * Factory method for creating an empty/negative result cache envelope.
     */
    public static <T> RecommendationCacheEnvelope<T> empty(
            String category,
            String cacheKey,
            long ttlSeconds) {

        return RecommendationCacheEnvelope.<T>builder()
                .schemaVersion(CURRENT_SCHEMA_VERSION)
                .category(category)
                .cacheKey(cacheKey)
                .cachedAtEpochMs(System.currentTimeMillis())
                .ttlSeconds(ttlSeconds)
                .emptyResult(true)
                .data(null)
                .build();
    }
}
