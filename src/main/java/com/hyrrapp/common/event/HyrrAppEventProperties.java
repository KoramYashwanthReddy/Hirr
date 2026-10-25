package com.hyrrapp.common.event;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for HirrApp Event Bus & Asynchronous Messaging Platform (Module 15).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.event")
public class HyrrAppEventProperties {

    /** Whether the event bus is globally enabled */
    private boolean enabled = true;

    /** Whether asynchronous event dispatch is enabled */
    private boolean asyncEnabled = true;

    /** Thread pool core size for asynchronous event workers */
    private int workerCorePoolSize = 4;

    /** Thread pool maximum size for asynchronous event workers */
    private int workerMaxPoolSize = 16;

    /** Queue capacity for pending asynchronous events */
    private int workerQueueCapacity = 1000;

    /** Maximum retry attempts for transient consumer failures */
    private int maxRetryAttempts = 3;

    /** Initial retry backoff in milliseconds */
    private long initialRetryBackoffMs = 100;

    /** Exponential backoff multiplier */
    private double backoffMultiplier = 2.0;

    /** Maximum retry backoff in milliseconds */
    private long maxRetryBackoffMs = 3000;

    /** Maximum capacity of the quarantine / dead-letter buffer */
    private int quarantineCapacity = 500;

    /** Deduplication idempotency window in seconds */
    private int deduplicationWindowSeconds = 3600;
}
