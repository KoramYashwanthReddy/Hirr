package com.hyrrapp.search.slo;

/**
 * Enumeration of Service Level Indicator (SLI) types for HUSP (Module 55).
 * Represents measurable telemetry signals indicating search platform service quality.
 */
public enum SearchSliType {
    /**
     * Ratio of successful valid search requests to total valid search requests.
     */
    AVAILABILITY,

    /**
     * 95th percentile search API response time in milliseconds.
     */
    LATENCY_P95,

    /**
     * 99th percentile search API response time in milliseconds.
     */
    LATENCY_P99,

    /**
     * Ratio of successfully processed Kafka CDC ingestion events without dead-letter quarantine.
     */
    INGESTION_SUCCESS,

    /**
     * Elapsed duration between database write and search index visibility in milliseconds.
     */
    INDEX_FRESHNESS,

    /**
     * Ratio of search responses strictly maintaining tenant isolation, contract, and privacy tombstones.
     */
    CORRECTNESS
}

