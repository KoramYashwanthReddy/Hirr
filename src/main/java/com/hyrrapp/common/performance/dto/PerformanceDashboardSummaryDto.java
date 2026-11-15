package com.hyrrapp.common.performance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceDashboardSummaryDto {
    private Long totalSlos;
    private Long activeSlos;
    private Double sloComplianceRate;
    private Long totalBenchmarks;
    private Double averageLatencyMedianMs;
    private Double averageLatencyP95Ms;
    private Double averageLatencyP99Ms;
    private Double systemThroughputRps;
    private Integer hikariPoolActiveConnections;
    private Integer hikariPoolTotalConnections;
    private Double cacheHitRatioPercent;
    private Long activeConcurrencyLocks;
    private List<BenchmarkResultDto> recentBenchmarks;
}

