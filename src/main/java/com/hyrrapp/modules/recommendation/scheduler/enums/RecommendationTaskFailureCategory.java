package com.hyrrapp.modules.recommendation.scheduler.enums;

/**
 * Classification of recommendation task failures for retry policy determination.
 */
public enum RecommendationTaskFailureCategory {
    TRANSIENT_INFRASTRUCTURE,
    TRANSIENT_REDIS_ERROR,
    TRANSIENT_DATABASE_ERROR,
    LOCK_CONTENTION,
    TIMEOUT,
    EXPIRED_LEASE,
    EXHAUSTED_RETRIES,
    DATA_INTEGRITY_ERROR,
    STALE_DATA_VERSION,
    PERMANENT_ERROR,
    UNKNOWN_ERROR
}
