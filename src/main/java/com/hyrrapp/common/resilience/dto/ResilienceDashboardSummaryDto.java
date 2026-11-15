package com.hyrrapp.common.resilience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResilienceDashboardSummaryDto {
    private String systemHealth; // HEALTHY, DEGRADED, UNHEALTHY
    private Long totalMonitoredDependencies;
    private Long healthyDependencies;
    private Long degradedDependencies;
    private Long openCircuitsCount;
    private Long halfOpenCircuitsCount;
    private Long recentTimeoutsCount;
    private Long recentRetriesExhaustedCount;
    private Long recentBulkheadRejectionsCount;
    private Map<String, Object> metricsSnapshot;
    private List<CircuitBreakerStatusDto> circuits;
    private List<ResilienceEventDto> recentEvents;
    private OffsetDateTime generatedAt;
}

