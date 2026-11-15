package com.hyrrapp.common.observability.dto;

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
public class OperationalDashboardSummaryDto {
    private String systemStatus; // HEALTHY, DEGRADED, UNHEALTHY
    private Long totalServices;
    private Long healthyServices;
    private Long degradedServices;
    private Long unhealthyServices;
    
    private Long activeAlertsCount;
    private Long criticalAlertsCount;
    private Long majorAlertsCount;
    private Long minorAlertsCount;

    private Map<String, Object> systemMetrics; // p95Latency, heapUsedMb, heapMaxMb, dbPoolActive, dbPoolMax, outboxLag
    private List<MonitoredServiceDto> services;
    private List<AlertOccurrenceDto> activeAlerts;
    private OffsetDateTime generatedAt;
}

