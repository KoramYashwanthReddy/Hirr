package com.hyrrapp.modules.recommendation.service;

/**
 * Service managing automated retention cleanup for ephemeral recommendation data
 * (expired history and aged impressions).
 */
public interface RecommendationDataRetentionService {

    /**
     * Executes automated retention cleanup across recommendation history and impression tables.
     * Returns total number of purged records.
     */
    int executeRetentionCleanup();

    /**
     * Purges recommendation impressions older than the specified retention days.
     */
    int purgeOldImpressions(int retentionDays);

    /**
     * Purges recommendation history expired as of now.
     */
    int purgeExpiredHistory();
}
