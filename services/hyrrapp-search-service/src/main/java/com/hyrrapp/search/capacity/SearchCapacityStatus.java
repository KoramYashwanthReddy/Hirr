package com.hyrrapp.search.capacity;

/**
 * Health and capacity classification status for HUSP search platform.
 */
public enum SearchCapacityStatus {
    /**
     * Platform operating within nominal capacity thresholds.
     */
    HEALTHY,

    /**
     * Elevated query load or concurrency nearing warning limits.
     */
    WARN_ELEVATED_LOAD,

    /**
     * JVM heap utilization exceeding warning threshold (75%).
     */
    WARN_MEMORY_PRESSURE,

    /**
     * Concurrency bulkhead permits heavily utilized (>80%).
     */
    WARN_BULKHEAD_SATURATED,

    /**
     * Severe resource exhaustion or critical threshold breach.
     */
    CRITICAL_SATURATION
}

