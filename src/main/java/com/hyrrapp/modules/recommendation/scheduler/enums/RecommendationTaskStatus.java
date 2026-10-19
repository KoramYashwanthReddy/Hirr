package com.hyrrapp.modules.recommendation.scheduler.enums;

/**
 * Task lifecycle status states for recommendation background tasks.
 */
public enum RecommendationTaskStatus {
    QUEUED,
    RUNNING,
    RETRY_WAIT,
    COMPLETED,
    FAILED,
    CANCELLED
}
