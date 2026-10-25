package com.hyrrapp.modules.automation.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "hyrrapp.automation")
@Getter
@Setter
public class AutomationProperties {

    /**
     * Whether the background automation engine and outbox processor are enabled.
     */
    private boolean enabled = true;

    /**
     * Polling interval for outbox processing in milliseconds.
     */
    private long pollIntervalMs = 30000L;

    /**
     * Maximum number of outbox events / executions to claim in a single cycle.
     */
    private int batchSize = 50;

    /**
     * Maximum retry attempts for failed action executions.
     */
    private int maxAttempts = 3;

    /**
     * Base retry delay in seconds for exponential backoff.
     */
    private long retryDelaySeconds = 60L;

    /**
     * Maximum retry delay in seconds.
     */
    private long maxRetryDelaySeconds = 3600L;

    /** Lease duration for a claimed event/action before recovery may reclaim it. */
    private long claimLeaseSeconds = 300L;

    /** Number of days to retain processed outbox events before purge. Default 14 days. */
    private int outboxRetentionDays = 14;

    /** Number of days to retain completed consumer inbox deduplication records before purge. Default 30 days. */
    private int inboxRetentionDays = 30;

    /** Maximum batch size to delete in a single cleanup iteration. */
    private int cleanupBatchSize = 1000;
}
