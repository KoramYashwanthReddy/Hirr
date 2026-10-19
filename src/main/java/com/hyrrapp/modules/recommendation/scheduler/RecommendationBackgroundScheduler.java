package com.hyrrapp.modules.recommendation.scheduler;

import com.hyrrapp.modules.recommendation.scheduler.config.RecommendationSchedulingProperties;
import com.hyrrapp.modules.recommendation.scheduler.dto.EnqueueRecommendationTaskRequest;
import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import com.hyrrapp.modules.recommendation.scheduler.service.RecommendationBackgroundTaskService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Scheduled daemon orchestrating background task polling, worker thread dispatch,
 * stale worker lease recovery, periodic stale recommendation refresh, and old task retention pruning.
 */
@Component
@Slf4j
public class RecommendationBackgroundScheduler {

    private final RecommendationBackgroundTaskService taskService;
    private final RecommendationSchedulingProperties properties;
    private final TaskExecutor taskExecutor;

    public RecommendationBackgroundScheduler(
            RecommendationBackgroundTaskService taskService,
            RecommendationSchedulingProperties properties,
            @Qualifier("recommendationTaskExecutor") TaskExecutor taskExecutor) {
        this.taskService = taskService;
        this.properties = properties;
        this.taskExecutor = taskExecutor;
    }

    /**
     * Periodic task poller: claims batches of queued recommendation tasks
     * and dispatches them asynchronously to bounded worker pool.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.recommendation.scheduler.poll-interval-ms:5000}")
    public void pollAndDispatchTasks() {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            List<RecommendationBackgroundTask> claimed = taskService.claimNextTasks(properties.getBatchSize());
            if (!claimed.isEmpty()) {
                log.debug("Claimed {} recommendation tasks for background execution", claimed.size());
                for (RecommendationBackgroundTask task : claimed) {
                    taskExecutor.execute(() -> taskService.processClaimedTask(task));
                }
            }
        } catch (Exception e) {
            log.error("Error during recommendation task polling cycle: {}", e.getMessage());
        }
    }

    /**
     * Stale lease recovery job: scans for tasks stuck in RUNNING status past their lease expiry.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.recommendation.scheduler.stale-recovery-interval-ms:60000}")
    public void recoverStaleLeases() {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            int recovered = taskService.recoverStaleLeases();
            if (recovered > 0) {
                log.info("Recovered {} stale recommendation worker leases", recovered);
            }
        } catch (Exception e) {
            log.error("Error during recommendation stale lease recovery: {}", e.getMessage());
        }
    }

    /**
     * Periodic stale recommendation refresh: triggers periodic refresh of stale recommendation sets.
     */
    @Scheduled(cron = "${hyrrapp.recommendation.scheduler.refresh-cron:0 0 */4 * * *}")
    public void schedulePeriodicStaleRefresh() {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            String timeWindowKey = "SCHEDULED_STALE_REFRESH:" + LocalDate.now() + ":" + (LocalTime.now().getHour() / 4);
            taskService.enqueueTask(EnqueueRecommendationTaskRequest.builder()
                    .taskType(RecommendationTaskType.SCHEDULED_STALE_REFRESH)
                    .priority(8) // Background routine priority
                    .idempotencyKey(timeWindowKey)
                    .correlationId("cron-stale-refresh")
                    .build());
            log.info("Triggered scheduled stale recommendation refresh for window {}", timeWindowKey);
        } catch (Exception e) {
            log.error("Error triggering scheduled stale refresh: {}", e.getMessage());
        }
    }

    /**
     * Retention maintenance job: prunes old completed, failed, or cancelled tasks.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.recommendation.scheduler.cleanup-interval-ms:3600000}")
    public void cleanupOldTasks() {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            taskService.pruneOldTasks();
        } catch (Exception e) {
            log.error("Error during recommendation task retention cleanup: {}", e.getMessage());
        }
    }
}
