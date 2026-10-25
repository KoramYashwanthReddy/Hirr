package com.hyrrapp.common.performance;

import lombok.Builder;
import lombok.Value;

import java.util.List;

/**
 * Result of comparing a current benchmark run against an established baseline (Module 55).
 */
@Value
@Builder
public class RegressionAnalysisResult {

    boolean passed;
    String workloadName;
    double baselineP95Ms;
    double currentP95Ms;
    double p95ChangePercent;
    double baselineThroughputRps;
    double currentThroughputRps;
    double throughputChangePercent;
    double baselineErrorRatePercent;
    double currentErrorRatePercent;
    List<String> detectedRegressions;
}
