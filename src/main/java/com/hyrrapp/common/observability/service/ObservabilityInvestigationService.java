package com.hyrrapp.common.observability.service;

import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;
import java.util.concurrent.Callable;

/**
 * Service managing operational investigation, trace waterfalls, dynamic log level overrides,
 * background job context execution, and trace simulation (Module 106).
 */
public interface ObservabilityInvestigationService {

    ObservabilityCatalogDto getObservabilityCatalog();

    ObservabilityConfigDto getObservabilityConfig();

    ObservabilityConfigDto updateLogLevel(UpdateLogLevelRequest request, UserPrincipal principal);

    List<TraceSpanSummaryDto> getRecentTraces(String traceId, String name, String status, Long minDurationMs, int limit);

    TraceInvestigationDetailDto getTraceDetail(String traceId);

    SimulateTraceResultDto simulateCorrelatedTrace(SimulateTraceRequest request, UserPrincipal principal);

    RedactionTestResponse testRedaction(String text);

    void executeWithJobContext(String jobType, String jobId, Runnable job);

    <T> T executeWithRetry(String operationName, String correlationId, int attempt, Callable<T> callable) throws Exception;
}

