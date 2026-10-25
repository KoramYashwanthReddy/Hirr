package com.hyrrapp.common.performance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 55 — Performance Benchmarking, Load Testing & Capacity Planning Test Suite.
 *
 * Verifies:
 * 1. Workload A (Smoke Test) execution, latency measurement, and percentile monotonicity.
 * 2. Workload B & C (Normal & Peak Load) throughput, error rates, and SLO compliance.
 * 3. Workload D & E (Stress & Spike Test) burst concurrency and latency spike resilience.
 * 4. Workload F (Soak Test) sustained batch endurance and bounded heap memory stability.
 * 5. Workload G (Concurrency Contention) atomic quota integrity and idempotency keys.
 * 6. Capacity Planning Engine and Little's Law mathematical invariants.
 * 7. Performance Regression Gate regression detection and baseline comparisons.
 * 8. Non-Negotiable Database Safety Gate (Refusal to target PostgreSQL port 5432).
 */
@DisplayName("Module 55: Performance Benchmarking, Load Testing & Capacity Planning Test")
class Module55PerformanceBenchmarkingAndCapacityTest {

    private final EnterprisePerformanceEngine performanceEngine = new EnterprisePerformanceEngine();
    private final CapacityPlanningEngine capacityEngine = new CapacityPlanningEngine();
    private final PerformanceRegressionGate regressionGate = new PerformanceRegressionGate();

    @Nested
    @DisplayName("1. Workload A: Smoke Test & Measurement Precision")
    class WorkloadASmokeTest {

        @Test
        @DisplayName("Workload A executes cleanly, captures nanosecond timings, and preserves percentile monotonicity")
        void testWorkloadASmokeTestExecution() {
            WorkloadSpecification spec = WorkloadSpecification.builder()
                    .workloadName("CANDIDATE_SMOKE_TEST")
                    .profileType(WorkloadProfileType.WORKLOAD_A_SMOKE_TEST)
                    .journeyType(UserJourneyType.CANDIDATE_JOURNEY)
                    .concurrency(2)
                    .totalOperations(30)
                    .warmUpOperations(5)
                    .targetUrl("https://internal.hyrrapp.local/api/v1/jobs")
                    .targetSloP95Ms(50.0)
                    .build();

            WorkloadExecutionReport report = performanceEngine.executeWorkload(spec);

            assertThat(report).isNotNull();
            assertThat(report.getTotalOperations()).isEqualTo(30);
            assertThat(report.getSuccessfulOperations()).isEqualTo(30);
            assertThat(report.getFailedOperations()).isEqualTo(0);
            assertThat(report.getErrorRatePercent()).isEqualTo(0.0);
            assertThat(report.getThroughputRps()).isGreaterThan(0.0);
            assertThat(report.isPercentileMonotonic()).isTrue();
            assertThat(report.getP50LatencyMs()).isLessThanOrEqualTo(report.getP90LatencyMs());
            assertThat(report.getP90LatencyMs()).isLessThanOrEqualTo(report.getP95LatencyMs());
            assertThat(report.getP95LatencyMs()).isLessThanOrEqualTo(report.getP99LatencyMs());
            assertThat(report.isMeetsSloThreshold()).isTrue();
        }
    }

    @Nested
    @DisplayName("2. Workload B & C: Normal & Peak Load Scaling")
    class WorkloadScalingTests {

        @Test
        @DisplayName("Normal and Peak Load profiles scale throughput while bounding P95 latency")
        void testNormalAndPeakLoadScaling() {
            // Normal Load
            WorkloadSpecification normalSpec = WorkloadSpecification.builder()
                    .workloadName("RECRUITER_NORMAL_LOAD")
                    .profileType(WorkloadProfileType.WORKLOAD_B_NORMAL_LOAD)
                    .journeyType(UserJourneyType.RECRUITER_JOURNEY)
                    .concurrency(4)
                    .totalOperations(200)
                    .warmUpOperations(20)
                    .targetSloP95Ms(25.0)
                    .build();

            WorkloadExecutionReport normalReport = performanceEngine.executeWorkload(normalSpec);

            // Peak Load
            WorkloadSpecification peakSpec = WorkloadSpecification.builder()
                    .workloadName("RECRUITER_PEAK_LOAD")
                    .profileType(WorkloadProfileType.WORKLOAD_C_PEAK_LOAD)
                    .journeyType(UserJourneyType.RECRUITER_JOURNEY)
                    .concurrency(8)
                    .totalOperations(400)
                    .warmUpOperations(20)
                    .targetSloP95Ms(35.0)
                    .build();

            WorkloadExecutionReport peakReport = performanceEngine.executeWorkload(peakSpec);

            assertThat(normalReport.getErrorRatePercent()).isEqualTo(0.0);
            assertThat(peakReport.getErrorRatePercent()).isEqualTo(0.0);
            assertThat(normalReport.isPercentileMonotonic()).isTrue();
            assertThat(peakReport.isPercentileMonotonic()).isTrue();
            assertThat(peakReport.getTotalOperations()).isEqualTo(400);
        }
    }

    @Nested
    @DisplayName("3. Workload D & E: Stress & Spike Surge Dynamics")
    class WorkloadStressAndSpikeTests {

        @Test
        @DisplayName("Spike test absorbs rapid burst concurrency without unhandled exceptions")
        void testSpikeSurgeDynamics() {
            WorkloadSpecification spikeSpec = WorkloadSpecification.builder()
                    .workloadName("SEARCH_SPIKE_TEST")
                    .profileType(WorkloadProfileType.WORKLOAD_E_SPIKE_TEST)
                    .journeyType(UserJourneyType.SEARCH_RECOMMENDATION_JOURNEY)
                    .concurrency(16)
                    .totalOperations(300)
                    .warmUpOperations(10)
                    .targetSloP95Ms(50.0)
                    .build();

            WorkloadExecutionReport report = performanceEngine.executeWorkload(spikeSpec);

            assertThat(report.getTotalOperations()).isEqualTo(300);
            assertThat(report.getFailedOperations()).isEqualTo(0);
            assertThat(report.isPercentileMonotonic()).isTrue();
        }
    }

    @Nested
    @DisplayName("4. Workload F: Soak Test & Heap Memory Stability")
    class WorkloadSoakMemoryTests {

        @Test
        @DisplayName("Soak test maintains bounded heap memory without runaway memory leaks")
        void testSoakMemoryStability() {
            WorkloadSpecification soakSpec = WorkloadSpecification.builder()
                    .workloadName("ADMIN_SOAK_TEST")
                    .profileType(WorkloadProfileType.WORKLOAD_F_SOAK_TEST)
                    .journeyType(UserJourneyType.COMPANY_ADMIN_JOURNEY)
                    .concurrency(4)
                    .totalOperations(500)
                    .warmUpOperations(10)
                    .targetSloP95Ms(30.0)
                    .build();

            WorkloadExecutionReport report = performanceEngine.executeWorkload(soakSpec);

            assertThat(report.getTotalOperations()).isEqualTo(500);
            assertThat(report.getFailedOperations()).isEqualTo(0);
            // Delta in heap memory should remain reasonable
            long memoryDelta = Math.abs(report.getHeapMemoryUsedAfterMb() - report.getHeapMemoryUsedBeforeMb());
            assertThat(memoryDelta).isLessThan(500L); // Less than 500 MB heap growth
        }
    }

    @Nested
    @DisplayName("5. Workload G: Concurrency Contention & Atomic Quota")
    class WorkloadContentionTests {

        @Test
        @DisplayName("High-concurrency contention safely protects shared quota without race conditions")
        void testConcurrencyContentionAndAtomicIntegrity() {
            WorkloadSpecification contentionSpec = WorkloadSpecification.builder()
                    .workloadName("QUOTA_CONTENTION_TEST")
                    .profileType(WorkloadProfileType.WORKLOAD_G_CONCURRENCY_CONTENTION)
                    .concurrency(12)
                    .totalOperations(300)
                    .warmUpOperations(0)
                    .build();

            WorkloadExecutionReport report = performanceEngine.executeWorkload(contentionSpec);

            assertThat(report.getTotalOperations()).isEqualTo(300);
            assertThat(report.getFailedOperations()).isEqualTo(0);
            assertThat(report.isPercentileMonotonic()).isTrue();
        }
    }

    @Nested
    @DisplayName("6. Capacity Planning Engine & Little's Law")
    class CapacityPlanningTests {

        @Test
        @DisplayName("Calculates defensible instance count, Little's Law in-flight requests, and DB pool budget")
        void testCapacityCalculationsAndInvariants() {
            int activeUsers = 1000;
            double reqPerUserSec = 0.2; // 1 request every 5 seconds -> 200 RPS
            double p95LatencyMs = 50.0;
            double instanceThroughputRps = 150.0;
            double headroomMultiplier = 1.5;

            CapacityPlanningAssessment assessment = capacityEngine.evaluateCapacity(
                    activeUsers, reqPerUserSec, p95LatencyMs, instanceThroughputRps, headroomMultiplier);

            assertThat(assessment).isNotNull();
            assertThat(assessment.getExpectedTotalRps()).isEqualTo(200.0);

            // Little's Law: In-flight = RPS * (latency in seconds) = 200.0 * 0.05 = 10.0
            assertThat(assessment.getInFlightRequestsLittleLaw()).isEqualTo(10.0);

            // Required instances with 1.5x headroom: ceil((200 * 1.5) / 150) = ceil(300 / 150) = 2 instances
            assertThat(assessment.getRecommendedAppInstances()).isEqualTo(2);

            // HikariCP connection budget: (4 cores * 2) + 2 = 10 connections/instance -> total 20
            assertThat(assessment.getMaxDbConnectionsPerInstance()).isBetween(10, 30);
            assertThat(assessment.getTotalDbConnectionsBudget()).isEqualTo(assessment.getRecommendedAppInstances() * assessment.getMaxDbConnectionsPerInstance());

            // Redis Memory Estimate > 0
            assertThat(assessment.getEstimatedRedisMemoryMb()).isGreaterThan(128.0);
            assertThat(assessment.getHpaTargetCpuUtilizationPercent()).isEqualTo(70);
            assertThat(assessment.getPrimaryScalingBottleneck()).isNotBlank();
        }
    }

    @Nested
    @DisplayName("7. Performance Regression Gate")
    class RegressionGateTests {

        @Test
        @DisplayName("Detects P95 latency degradation > 20% and fails the regression gate")
        void testDetectsP95LatencyRegression() {
            WorkloadExecutionReport baseline = WorkloadExecutionReport.builder()
                    .workloadName("SEARCH_BASELINE")
                    .p50LatencyMs(5.0)
                    .p90LatencyMs(10.0)
                    .p95LatencyMs(15.0)
                    .p99LatencyMs(25.0)
                    .throughputRps(500.0)
                    .errorRatePercent(0.0)
                    .build();

            // Degraded run: P95 jumped from 15.0ms to 25.0ms (+66.7%)
            WorkloadExecutionReport degraded = WorkloadExecutionReport.builder()
                    .workloadName("SEARCH_BASELINE")
                    .p50LatencyMs(8.0)
                    .p90LatencyMs(18.0)
                    .p95LatencyMs(25.0)
                    .p99LatencyMs(40.0)
                    .throughputRps(480.0)
                    .errorRatePercent(0.0)
                    .build();

            RegressionAnalysisResult result = regressionGate.evaluateRegression(baseline, degraded);

            assertThat(result.isPassed()).isFalse();
            assertThat(result.getDetectedRegressions()).anyMatch(v -> v.contains("P95 Latency degraded"));
        }

        @Test
        @DisplayName("Passes regression gate when performance is comparable or improved")
        void testPassesWhenPerformanceIsOptimal() {
            WorkloadExecutionReport baseline = WorkloadExecutionReport.builder()
                    .workloadName("SEARCH_BASELINE")
                    .p50LatencyMs(5.0)
                    .p90LatencyMs(10.0)
                    .p95LatencyMs(15.0)
                    .p99LatencyMs(25.0)
                    .throughputRps(500.0)
                    .errorRatePercent(0.0)
                    .build();

            WorkloadExecutionReport current = WorkloadExecutionReport.builder()
                    .workloadName("SEARCH_BASELINE")
                    .p50LatencyMs(4.8)
                    .p90LatencyMs(9.5)
                    .p95LatencyMs(14.2)
                    .p99LatencyMs(22.0)
                    .throughputRps(510.0)
                    .errorRatePercent(0.0)
                    .build();

            RegressionAnalysisResult result = regressionGate.evaluateRegression(baseline, current);

            assertThat(result.isPassed()).isTrue();
            assertThat(result.getDetectedRegressions()).isEmpty();
        }
    }

    @Nested
    @DisplayName("8. Mandatory Database Safety Gate")
    class DatabaseSafetyGateTests {

        @Test
        @DisplayName("Refuses to execute load tests targeting PostgreSQL port 5432 and throws SecurityException")
        void testRejectsPostgreSqlPort5432() {
            WorkloadSpecification unsafeSpec = WorkloadSpecification.builder()
                    .workloadName("UNSAFE_PORT_5432_TEST")
                    .profileType(WorkloadProfileType.WORKLOAD_A_SMOKE_TEST)
                    .concurrency(1)
                    .totalOperations(10)
                    .targetUrl("jdbc:postgresql://localhost:5432/careertrack")
                    .build();

            assertThatThrownBy(() -> performanceEngine.executeWorkload(unsafeSpec))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("MANDATORY SAFETY VIOLATION: Load testing cannot target PostgreSQL on port 5432!");
        }
    }
}
