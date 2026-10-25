package com.hyrrapp.common.saga;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for Distributed Saga Orchestration (Module 17).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.saga")
public class SagaProperties {

    /** Whether the background Saga execution and recovery engine is enabled. */
    private boolean enabled = true;

    /** Duration in seconds a worker can hold an execution lease before it is considered expired. */
    private int leaseDurationSeconds = 60;

    /** Maximum automatic retry attempts for transient step failures. */
    private int maxRetryAttempts = 3;

    /** Initial backoff delay in seconds for step retries. */
    private int initialRetryBackoffSeconds = 2;

    /** Maximum backoff delay in seconds. */
    private int maxRetryBackoffSeconds = 120;

    /** Interval in milliseconds between scheduled recovery sweeps. */
    private long pollIntervalMs = 10000L;

    /** Maximum number of Sagas claimed in a single batch sweep. */
    private int batchSize = 25;

    /** Number of days to retain terminal COMPLETED and COMPENSATED Sagas before purge. Default 30 days. */
    private int retentionDays = 30;

    /** Batch size for retention cleanup. */
    private int cleanupBatchSize = 500;
}
