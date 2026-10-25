package com.hyrrapp.common.performance;

import lombok.Builder;
import lombok.Value;

/**
 * Encapsulates the configuration and safety parameters for a load test workload (Module 55).
 */
@Value
@Builder
public class WorkloadSpecification {

    String workloadName;
    WorkloadProfileType profileType;
    UserJourneyType journeyType;
    int concurrency;
    int totalOperations;
    int warmUpOperations;
    double targetRps;
    int maxDurationSeconds;
    String targetUrl;
    double stopConditionErrorRatePercent;
    double stopConditionMaxLatencyMs;
    double targetSloP95Ms;

    public void validateSafetyConstraints() {
        if (concurrency < 1) {
            throw new IllegalArgumentException("Concurrency must be at least 1");
        }
        if (totalOperations < 1) {
            throw new IllegalArgumentException("Total operations must be at least 1");
        }
        if (targetUrl != null) {
            String lower = targetUrl.toLowerCase();
            // MANDATORY DATABASE SAFETY GATE: NEVER target PostgreSQL on port 5432!
            if (lower.contains(":5432") || lower.contains("jdbc:postgresql")) {
                throw new SecurityException("MANDATORY SAFETY VIOLATION: Load testing cannot target PostgreSQL on port 5432!");
            }
        }
    }
}
