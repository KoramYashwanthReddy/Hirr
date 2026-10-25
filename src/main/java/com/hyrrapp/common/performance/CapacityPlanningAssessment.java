package com.hyrrapp.common.performance;

import lombok.Builder;
import lombok.Value;

/**
 * Encapsulates the results of mathematical capacity planning calculations (Module 55).
 */
@Value
@Builder
public class CapacityPlanningAssessment {

    int activeConcurrentUsers;
    double requestsPerUserPerSec;
    double expectedTotalRps;
    double measuredP95LatencyMs;
    double inFlightRequestsLittleLaw;
    double measuredThroughputPerInstanceRps;
    double targetHeadroomMultiplier;
    int recommendedAppInstances;
    int maxDbConnectionsPerInstance;
    int totalDbConnectionsBudget;
    double estimatedRedisMemoryMb;
    int hpaTargetCpuUtilizationPercent;
    String primaryScalingBottleneck;
    String assessmentSummary;
}
