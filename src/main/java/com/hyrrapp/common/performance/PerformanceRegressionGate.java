package com.hyrrapp.common.performance;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Evaluates performance regression gates between current workload benchmarks and baselines (Module 55).
 */
@Service
public class PerformanceRegressionGate {

    private static final double MAX_P95_DEGRADATION_PERCENT = 20.0;
    private static final double MAX_THROUGHPUT_DROP_PERCENT = 15.0;
    private static final double MAX_ERROR_RATE_INCREASE_PERCENT = 0.1;

    /**
     * Compares a current execution report against an authoritative baseline report.
     *
     * @param baseline Baseline benchmark report
     * @param current  Current execution report under comparable workload
     * @return Regression analysis result
     */
    public RegressionAnalysisResult evaluateRegression(WorkloadExecutionReport baseline,
                                                       WorkloadExecutionReport current) {
        if (baseline == null || current == null) {
            throw new IllegalArgumentException("Both baseline and current reports are required for regression analysis");
        }

        List<String> violations = new ArrayList<>();

        // 1. P95 Latency Regression Check (> 20% increase)
        double p95ChangePercent = 0.0;
        if (baseline.getP95LatencyMs() > 0) {
            p95ChangePercent = ((current.getP95LatencyMs() - baseline.getP95LatencyMs()) / baseline.getP95LatencyMs()) * 100.0;
            p95ChangePercent = Math.round(p95ChangePercent * 10.0) / 10.0;
            if (p95ChangePercent > MAX_P95_DEGRADATION_PERCENT) {
                violations.add(String.format("P95 Latency degraded by %.1f%% (Baseline: %.2fms, Current: %.2fms, Threshold: %.1f%%)",
                        p95ChangePercent, baseline.getP95LatencyMs(), current.getP95LatencyMs(), MAX_P95_DEGRADATION_PERCENT));
            }
        }

        // 2. Throughput Regression Check (> 15% drop)
        double throughputChangePercent = 0.0;
        if (baseline.getThroughputRps() > 0) {
            throughputChangePercent = ((current.getThroughputRps() - baseline.getThroughputRps()) / baseline.getThroughputRps()) * 100.0;
            throughputChangePercent = Math.round(throughputChangePercent * 10.0) / 10.0;
            if (throughputChangePercent < -MAX_THROUGHPUT_DROP_PERCENT) {
                violations.add(String.format("Throughput dropped by %.1f%% (Baseline: %.1f RPS, Current: %.1f RPS, Threshold: %.1f%%)",
                        Math.abs(throughputChangePercent), baseline.getThroughputRps(), current.getThroughputRps(), MAX_THROUGHPUT_DROP_PERCENT));
            }
        }

        // 3. Error Rate Regression Check (> 0.1% increase)
        double errorRateDelta = current.getErrorRatePercent() - baseline.getErrorRatePercent();
        errorRateDelta = Math.round(errorRateDelta * 100.0) / 100.0;
        if (errorRateDelta > MAX_ERROR_RATE_INCREASE_PERCENT) {
            violations.add(String.format("Error rate increased by %.2f%% (Baseline: %.2f%%, Current: %.2f%%, Threshold: +%.2f%%)",
                    errorRateDelta, baseline.getErrorRatePercent(), current.getErrorRatePercent(), MAX_ERROR_RATE_INCREASE_PERCENT));
        }

        boolean passed = violations.isEmpty();

        return RegressionAnalysisResult.builder()
                .passed(passed)
                .workloadName(current.getWorkloadName())
                .baselineP95Ms(baseline.getP95LatencyMs())
                .currentP95Ms(current.getP95LatencyMs())
                .p95ChangePercent(p95ChangePercent)
                .baselineThroughputRps(baseline.getThroughputRps())
                .currentThroughputRps(current.getThroughputRps())
                .throughputChangePercent(throughputChangePercent)
                .baselineErrorRatePercent(baseline.getErrorRatePercent())
                .currentErrorRatePercent(current.getErrorRatePercent())
                .detectedRegressions(violations)
                .build();
    }
}
