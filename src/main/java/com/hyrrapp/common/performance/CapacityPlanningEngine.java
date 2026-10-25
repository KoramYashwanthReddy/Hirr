package com.hyrrapp.common.performance;

import org.springframework.stereotype.Service;

/**
 * Mathematical capacity planning engine for HirrApp (Module 55).
 * Implements Little's Law, HikariCP database connection sizing, and instance scaling formulas.
 */
@Service
public class CapacityPlanningEngine {

    private static final int DEFAULT_CPU_CORES = 4;
    private static final int POSTGRESQL_SAFE_MAX_CONNECTIONS = 150;

    /**
     * Calculates required infrastructure capacity based on measured performance metrics and user workload models.
     *
     * @param activeUsers               Number of concurrent active users
     * @param requestsPerUserPerSec     Average HTTP request frequency per user (e.g. 0.2 RPS = 1 request every 5s)
     * @param measuredP95LatencyMs      Measured P95 response latency in milliseconds
     * @param measuredInstanceThroughput Measured sustainable throughput per application pod/instance in RPS
     * @param headroomMultiplier        Safety headroom multiplier (e.g. 1.5 for 50% burst headroom)
     * @return Full capacity assessment
     */
    public CapacityPlanningAssessment evaluateCapacity(int activeUsers,
                                                      double requestsPerUserPerSec,
                                                      double measuredP95LatencyMs,
                                                      double measuredInstanceThroughput,
                                                      double headroomMultiplier) {
        int safeUsers = Math.max(1, activeUsers);
        double safeReqRate = Math.max(0.01, requestsPerUserPerSec);
        double safeP95 = Math.max(0.1, measuredP95LatencyMs);
        double safeThroughput = Math.max(1.0, measuredInstanceThroughput);
        double safeHeadroom = Math.max(1.0, headroomMultiplier);

        // 1. Expected aggregate request rate: Expected RPS = Users * Req/s
        double expectedTotalRps = Math.round((safeUsers * safeReqRate) * 100.0) / 100.0;

        // 2. Little's Law: L = Lambda * W (In-flight concurrency = Throughput * Latency)
        double inFlightLittleLaw = Math.round((expectedTotalRps * (safeP95 / 1000.0)) * 100.0) / 100.0;

        // 3. Recommended Application Instances with Headroom
        double effectiveWorkloadRps = expectedTotalRps * safeHeadroom;
        int recommendedInstances = (int) Math.ceil(effectiveWorkloadRps / safeThroughput);
        recommendedInstances = Math.max(1, recommendedInstances);

        // 4. HikariCP Database Connection Pool Budget per Instance
        // Formula: Connections = ((Core_Count * 2) + 2)
        int maxDbConnectionsPerInstance = Math.max(10, Math.min(30, (DEFAULT_CPU_CORES * 2) + 2));
        int totalDbConnectionsBudget = recommendedInstances * maxDbConnectionsPerInstance;

        // 5. Redis In-Memory Working Set Estimation
        // 2.5 KB per active user session state + 128 MB baseline rate-limiting & cache aside
        double estimatedRedisMemoryMb = Math.round(((safeUsers * 2.5 / 1024.0) + 128.0) * 10.0) / 10.0;

        // 6. Scaling Bottleneck Analysis
        String bottleneck;
        if (totalDbConnectionsBudget > POSTGRESQL_SAFE_MAX_CONNECTIONS) {
            bottleneck = "DATABASE_CONNECTION_POOL_EXHAUSTION: Total requested connections ("
                    + totalDbConnectionsBudget + ") exceeds safe PostgreSQL max_connections ("
                    + POSTGRESQL_SAFE_MAX_CONNECTIONS + "). Requires PgBouncer or connection pool downsizing.";
        } else if (inFlightLittleLaw > (recommendedInstances * 200)) {
            bottleneck = "APPLICATION_THREAD_POOL_SATURATION: In-flight concurrency ("
                    + inFlightLittleLaw + ") exceeds Spring Boot Tomcat default worker queue.";
        } else {
            bottleneck = "BALANCED_HORIZONTAL_SCALE: Bottleneck will naturally occur at database I/O beyond "
                    + (POSTGRESQL_SAFE_MAX_CONNECTIONS / maxDbConnectionsPerInstance) + " instances.";
        }

        String summary = String.format(
                "Workload: %d users @ %.2f req/s -> %.2f RPS (In-flight: %.2f). Requires %d instances (each %d DB conns, total %d DB conns).",
                safeUsers, safeReqRate, expectedTotalRps, inFlightLittleLaw, recommendedInstances,
                maxDbConnectionsPerInstance, totalDbConnectionsBudget);

        return CapacityPlanningAssessment.builder()
                .activeConcurrentUsers(safeUsers)
                .requestsPerUserPerSec(safeReqRate)
                .expectedTotalRps(expectedTotalRps)
                .measuredP95LatencyMs(safeP95)
                .inFlightRequestsLittleLaw(inFlightLittleLaw)
                .measuredThroughputPerInstanceRps(safeThroughput)
                .targetHeadroomMultiplier(safeHeadroom)
                .recommendedAppInstances(recommendedInstances)
                .maxDbConnectionsPerInstance(maxDbConnectionsPerInstance)
                .totalDbConnectionsBudget(totalDbConnectionsBudget)
                .estimatedRedisMemoryMb(estimatedRedisMemoryMb)
                .hpaTargetCpuUtilizationPercent(70)
                .primaryScalingBottleneck(bottleneck)
                .assessmentSummary(summary)
                .build();
    }
}
