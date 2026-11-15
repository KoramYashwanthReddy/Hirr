package com.hyrrapp.modules.support.monitoring.adapter;

import com.hyrrapp.modules.support.monitoring.dto.*;

import java.util.List;
import java.util.Optional;

public interface AutomationSourceAdapter {
    AutomationSource getSource();
    List<UnifiedExecutionDto> findExecutions(MonitoringQueryFilter filter);
    Optional<UnifiedExecutionDto> findExecutionById(String recordId);
    List<ExecutionTimelineEventDto> getTimelineEvents(String correlationId, String sourceRecordId);
    boolean supportsRecovery();
    RecoveryResultDto executeRecovery(RecoveryRequestDto request, String performedBy);
}

