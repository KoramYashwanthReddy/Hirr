package com.hyrrapp.modules.recommendation.scheduler.service;

import com.hyrrapp.modules.recommendation.scheduler.dto.EnqueueRecommendationTaskRequest;
import com.hyrrapp.modules.recommendation.scheduler.dto.RecommendationSchedulerMetricsDto;
import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;

import java.util.List;

/**
 * Enterprise service interface for background recommendation processing, durable task tracking,
 * scheduling, atomic leasing, retry backoff, and distributed recovery.
 */
public interface RecommendationBackgroundTaskService {

    /**
     * Enqueues a recommendation background task with idempotency deduplication and version tracking.
     * If an equivalent active task is already queued or running, coalesces without duplicate insertion.
     */
    RecommendationBackgroundTask enqueueTask(EnqueueRecommendationTaskRequest request);

    /**
     * Atomically claims eligible candidate tasks whose scheduled time has arrived.
     * Assigns lease token, expiry timestamp, and updates status to RUNNING.
     */
    List<RecommendationBackgroundTask> claimNextTasks(int batchSize);

    /**
     * Dispatches and processes an individual claimed task.
     * Manages status transitions, Module 28 cache invalidation/refresh, retry backoff, and failure categorization.
     */
    void processClaimedTask(RecommendationBackgroundTask task);

    /**
     * Scans for RUNNING tasks whose lease has expired without completion and recovers them for retry.
     */
    int recoverStaleLeases();

    /**
     * Prunes old completed, failed, or cancelled tasks past the retention period.
     */
    int pruneOldTasks();

    /**
     * Cancels an active or pending task if not yet executing.
     */
    RecommendationBackgroundTask cancelTask(String taskId, String reason);

    /**
     * Retries an eligible failed task by resetting attempt count and scheduling immediately.
     */
    RecommendationBackgroundTask retryTask(String taskId);

    /**
     * Retrieves sanitized operational metrics.
     */
    RecommendationSchedulerMetricsDto getMetrics();

    /**
     * Retrieves an individual task by taskId.
     */
    RecommendationBackgroundTask getTask(String taskId);

    /**
     * Retrieves recent failed tasks for administrative inspection.
     */
    List<RecommendationBackgroundTask> getRecentFailedTasks(int limit);

    /**
     * Retrieves recent tasks for a specific user.
     */
    List<RecommendationBackgroundTask> getTasksByUserId(Long userId, int limit);
}
