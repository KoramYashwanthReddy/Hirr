package com.hyrrapp.notification.redis;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Module 37: Redis Architecture, Configuration & Reliability Properties.
 * Governs connection timeouts, connection pooling, and operation-specific TTLs.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.notification.redis")
public class NotificationRedisProperties {

    /**
     * Whether Redis integration is enabled for this service.
     * Default false enables safe local development with bounded in-memory fallback.
     */
    private boolean enabled = false;

    private String host = "localhost";
    private int port = 6379;
    private String password = "";
    private int database = 0;
    private boolean ssl = false;

    private long connectTimeoutMs = 2000;
    private long commandTimeoutMs = 2000;

    // Lettuce connection pool parameters
    private int poolMaxActive = 16;
    private int poolMaxIdle = 8;
    private int poolMinIdle = 2;
    private long poolMaxWaitMs = 2000;

    // Operation-specific TTLs (seconds)
    private long preferenceTtlSeconds = 300;     // Category A: 5 minutes
    private long unreadCountTtlSeconds = 60;     // Category A: 1 minute
    private long dedupTtlSeconds = 86400;        // Category B/C: 24 hours
    private long lockDefaultTtlSeconds = 60;     // Category B: 60 seconds
    private long rateLimitWindowSeconds = 60;    // Category C: 60 seconds

    // Fallback and failure resilience
    private boolean fallbackToMemory = true;
    private long warningThrottleIntervalMs = 30000; // Suppress repetitive failure logs
}

