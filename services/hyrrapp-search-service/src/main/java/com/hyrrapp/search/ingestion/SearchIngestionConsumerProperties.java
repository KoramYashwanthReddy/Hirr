package com.hyrrapp.search.ingestion;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for HUSP Kafka search ingestion consumers.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.ingestion")
public class SearchIngestionConsumerProperties {

    /**
     * Whether Kafka search ingestion consumers are enabled.
     */
    private boolean enabled = true;

    /**
     * Comma-separated list of Kafka broker URLs.
     */
    private String bootstrapServers = "localhost:9094";

    /**
     * Consumer group ID for HUSP search ingestion workers.
     */
    private String groupId = "husp-search-ingestion-v1";

    /**
     * Offset reset strategy when no previous offset exists ('earliest', 'latest', 'none').
     */
    private String autoOffsetReset = "earliest";

    /**
     * Number of concurrent consumer listener threads per topic.
     */
    private int concurrency = 1;

    /**
     * Maximum records returned in a single poll.
     */
    private int maxPollRecords = 50;

    /**
     * Max poll interval in milliseconds before consumer is deemed dead.
     */
    private int maxPollIntervalMs = 300000;

    /**
     * Session timeout in milliseconds.
     */
    private int sessionTimeoutMs = 45000;

    /**
     * Heartbeat interval in milliseconds.
     */
    private int heartbeatIntervalMs = 15000;

    /**
     * Maximum retry attempts for transient consumer processing failures.
     */
    private int maxRetryAttempts = 3;

    /**
     * Backoff interval in milliseconds between retry attempts.
     */
    private long backoffIntervalMs = 1000L;

    /**
     * Whether to route permanently failed or poison events to Dead-Letter Topics.
     */
    private boolean enableDltRouting = true;

    /**
     * Graceful shutdown timeout in milliseconds.
     */
    private int shutdownTimeoutMs = 10000;
}

