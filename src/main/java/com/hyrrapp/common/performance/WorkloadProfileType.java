package com.hyrrapp.common.performance;

/**
 * Standard workload profile categories for Module 55 performance engineering.
 */
public enum WorkloadProfileType {
    /**
     * Workload A: Minimal concurrency and iterations to verify infrastructure and health.
     */
    WORKLOAD_A_SMOKE_TEST,

    /**
     * Workload B: Expected routine operational traffic with realistic user journeys.
     */
    WORKLOAD_B_NORMAL_LOAD,

    /**
     * Workload C: Anticipated peak traffic evaluating resource saturation and queue dynamics.
     */
    WORKLOAD_C_PEAK_LOAD,

    /**
     * Workload D: Load exceeding design capacity to evaluate graceful degradation and recovery.
     */
    WORKLOAD_D_STRESS_TEST,

    /**
     * Workload E: Sudden step-function surge to evaluate thread pools, buffers, and queue growth.
     */
    WORKLOAD_E_SPIKE_TEST,

    /**
     * Workload F: Extended sustained execution evaluating memory stability and garbage collection.
     */
    WORKLOAD_F_SOAK_TEST,

    /**
     * Workload G: Concurrent contention on atomic limits, idempotency keys, and quota enforcement.
     */
    WORKLOAD_G_CONCURRENCY_CONTENTION
}
