package com.hyrrapp.search.slo;

/**
 * Incident severity classifications for HUSP (Module 55).
 * Follows enterprise SRE incident classification models.
 */
public enum SearchIncidentSeverity {
    /**
     * Critical search platform outage, confirmed cross-tenant exposure, critical auth failure,
     * or severe index corruption affecting core search capabilities.
     */
    SEV_1_CRITICAL,

    /**
     * Major search domain degradation, persistent search failure rate exceeding 5%,
     * or persistent Kafka CDC ingestion pipeline halt.
     */
    SEV_2_HIGH,

    /**
     * Limited search functionality degradation, intermittent failures,
     * cache unavailability, or recoverable ingestion lag.
     */
    SEV_3_MEDIUM,

    /**
     * Minor operational anomalies, non-critical warnings, or isolated latency spikes
     * without significant user impact.
     */
    SEV_4_LOW
}

