package com.hyrrapp.modules.integration.health.model;

/**
 * Normalized health state across all integration pillars.
 *
 * Criteria:
 * - HEALTHY: Verified operational, error rates within safe thresholds (< 5%), no dead letters, no stalled queues.
 * - DEGRADED: Operational but elevated latency (> 1500ms), transient retries, or recent error rate 5%-25%.
 * - UNHEALTHY: Connection failed, invalid credentials, unreachable endpoint, error rate > 25%, or dead letters present.
 * - UNKNOWN: No verification executed yet, adapter does not support live probe, or no telemetry signals.
 * - DISABLED: Explicitly paused or deactivated by the user or administrator.
 */
public enum HealthState {
    HEALTHY,
    DEGRADED,
    UNHEALTHY,
    UNKNOWN,
    DISABLED
}
