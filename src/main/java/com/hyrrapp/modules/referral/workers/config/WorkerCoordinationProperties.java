package com.hyrrapp.modules.referral.workers.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Externalized configuration properties for background worker coordination (Module 93).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hirrapp.workers")
public class WorkerCoordinationProperties {

    /**
     * Whether coordinated background workers are enabled on this instance.
     */
    private boolean enabled = true;

    /**
     * Unique identifier for this application instance / container.
     */
    private String instanceId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    /**
     * Default lease duration for individual item tasks.
     */
    private int defaultLeaseSeconds = 60;

    /**
     * Default lease duration for sweep / leader job mutual exclusion locks.
     */
    private int leaderLeaseSeconds = 300;

    /**
     * Maximum retry attempts before routing to DEAD_LETTER.
     */
    private int maxRetryAttempts = 5;

    /**
     * Initial backoff duration before first retry.
     */
    private int initialBackoffSeconds = 5;

    /**
     * Maximum backoff delay cap for retries.
     */
    private int maxBackoffSeconds = 300;

    /**
     * Default batch limit for credit maturation sweep.
     */
    private int maturationBatchSize = 50;

    /**
     * Default batch limit for credit expiration sweep.
     */
    private int expirationBatchSize = 50;

    /**
     * Default batch limit for reservation expiration sweep.
     */
    private int reservationBatchSize = 50;

    /**
     * Recovery poller interval in milliseconds.
     */
    private long recoveryIntervalMs = 60000;
}

