package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemDiagnosticsResponse {
    private int cpuUsagePct;
    private String cpuTrend;

    private int memoryUsagePct;
    private long memoryUsedMb;
    private long memoryMaxMb;
    private String memoryTrend;

    private int diskUsagePct;
    private long diskUsedGb;
    private long diskTotalGb;
    private String diskTrend;

    private String serverUptime;
    private String uptimeStatus;

    // Database Connection Pool
    private String dbState;
    private int dbActiveConnections;
    private int dbIdleConnections;
    private int dbTotalConnections;
    private String dbConnectionTimeout;
    private double dbLatencyMs;

    // JVM Details
    private String javaVersion;
    private String jvmUptime;
    private String heapMemoryDetails;
    private long nonHeapMemoryMb;
    private long gcCycles;
    private String jvmThreads;

    // Lists
    private List<ResourceMetricPointDto> resourceUtilizationTrend;
    private List<SystemHealthCheckDto> systemHealthChecks;
    private List<SystemEventDto> recentSystemEvents;

    private String lastUpdated;
}
