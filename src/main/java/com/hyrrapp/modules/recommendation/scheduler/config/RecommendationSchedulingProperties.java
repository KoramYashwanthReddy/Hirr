package com.hyrrapp.modules.recommendation.scheduler.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for background recommendation processing, polling,
 * scheduling, and lease recovery.
 * Configured under prefix "hyrrapp.recommendation.scheduler".
 */
@Component
@ConfigurationProperties(prefix = "hyrrapp.recommendation.scheduler")
@Validated
@Getter
@Setter
public class RecommendationSchedulingProperties {

    /** Master switch for background recommendation task scheduler */
    private boolean enabled = true;

    /** Polling interval in milliseconds for claiming queued tasks */
    @Min(1000) @Max(60000)
    private long pollIntervalMs = 5000;

    /** Interval in milliseconds for recovering expired task leases */
    @Min(5000) @Max(300000)
    private long staleRecoveryIntervalMs = 60000;

    /** Interval in milliseconds for pruning old completed tasks */
    @Min(60000) @Max(86400000)
    private long cleanupIntervalMs = 3600000;

    /** Batch size of tasks claimed per polling cycle */
    @Min(1) @Max(100)
    private int batchSize = 10;

    /** Duration in seconds that a worker lease is valid before expiring */
    @Min(10) @Max(600)
    private long leaseDurationSeconds = 60;

    /** Maximum retry attempts for transiently failed tasks */
    @Min(1) @Max(10)
    private int maxRetryAttempts = 3;

    /** Core worker pool size for recommendation task executor */
    @Min(1) @Max(32)
    private int workerPoolCoreSize = 4;

    /** Max worker pool size for recommendation task executor */
    @Min(1) @Max(64)
    private int workerPoolMaxSize = 8;

    /** Queue capacity for recommendation task executor */
    @Min(10) @Max(1000)
    private int workerPoolQueueCapacity = 100;

    /** Cron expression for periodic stale recommendation refresh */
    private String refreshCron = "0 0 */4 * * *";

    /** Age in hours after which an inactive user profile is considered stale */
    @Min(1) @Max(168)
    private int staleProfileAgeHours = 24;

    /** Age in hours after which candidate matches should be refreshed */
    @Min(1) @Max(168)
    private int staleMatchesAgeHours = 12;

    /** Days to retain completed or terminal tasks before pruning */
    @Min(1) @Max(90)
    private int retentionDays = 7;
}
