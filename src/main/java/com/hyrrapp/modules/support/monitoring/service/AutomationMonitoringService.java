package com.hyrrapp.modules.support.monitoring.service;

import com.hyrrapp.modules.support.monitoring.dto.*;

import java.util.List;
import java.util.Optional;

public interface AutomationMonitoringService {
    MonitoringDashboardMetricsDto getDashboardMetrics(MonitoringQueryFilter filter);
    List<UnifiedExecutionDto> getUnifiedExecutions(MonitoringQueryFilter filter);
    Optional<UnifiedExecutionDto> getExecutionById(String sourceModule, String recordId);
    List<ExecutionTimelineEventDto> getExecutionTimeline(String correlationId, String sourceModule, String recordId);
}

