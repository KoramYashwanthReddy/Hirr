package com.hyrrapp.common.observability.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.common.observability.service.ObservabilityInvestigationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Enterprise Operational Observability & Investigation Controller (Module 106).
 * Exposes endpoints for distributed trace inspection, waterfall investigation,
 * dynamic log level adjustment, and sensitive data redaction verification.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/support/observability", "/api/v1/observability/operations"})
@RequiredArgsConstructor
public class SupportObservabilityController {

    private final ObservabilityInvestigationService investigationService;
    private final HyrrAppObservabilityHealthIndicator healthIndicator;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewObservability(principal)")
    public ResponseEntity<ApiResponse<ObservabilityCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Auditor/Admin [{}] requested observability architecture catalog",
                principal != null ? principal.getUsername() : "anonymous");
        ObservabilityCatalogDto catalog = investigationService.getObservabilityCatalog();
        return ResponseEntity.ok(ApiResponse.success("Observability catalog retrieved successfully", catalog));
    }

    @GetMapping("/health")
    @PreAuthorize("@supportSecurityEvaluator.canViewObservability(principal)")
    public ResponseEntity<ApiResponse<ObservabilityHealthSummaryDto>> getHealth(
            @AuthenticationPrincipal UserPrincipal principal) {
        Health health = healthIndicator.health();
        Map<String, Object> details = health.getDetails();
        ObservabilityConfigDto config = investigationService.getObservabilityConfig();

        ObservabilityHealthSummaryDto summary = ObservabilityHealthSummaryDto.builder()
                .status(health.getStatus().getCode())
                .timestamp(Instant.now())
                .databaseStatus(String.valueOf(details.getOrDefault("databaseConnectivity", "UNKNOWN")))
                .cacheSubsystem(String.valueOf(details.getOrDefault("cacheSubsystem", "UNKNOWN")))
                .tracingStatus(config.isTracingEnabled() ? "ENABLED" : "DISABLED")
                .traceExporter(config.getExporterType())
                .traceSampleRate(config.getSampleRate())
                .inMemorySpansCount(config.getInMemorySpansCount())
                .activeAlertsCount(0)
                .totalAlertRulesCount(8)
                .details(details)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Observability health status retrieved successfully", summary));
    }

    @GetMapping("/config")
    @PreAuthorize("@supportSecurityEvaluator.canViewObservability(principal)")
    public ResponseEntity<ApiResponse<ObservabilityConfigDto>> getConfig(
            @AuthenticationPrincipal UserPrincipal principal) {
        ObservabilityConfigDto config = investigationService.getObservabilityConfig();
        return ResponseEntity.ok(ApiResponse.success("Telemetry configuration retrieved successfully", config));
    }

    @PostMapping("/config/log-level")
    @PreAuthorize("@supportSecurityEvaluator.canManageObservabilityConfig(principal)")
    public ResponseEntity<ApiResponse<ObservabilityConfigDto>> updateLogLevel(
            @Valid @RequestBody UpdateLogLevelRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested log level update for logger [{}] to [{}]",
                principal != null ? principal.getUsername() : "anonymous",
                request.getLoggerName(), request.getLevel());
        ObservabilityConfigDto updated = investigationService.updateLogLevel(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Log level updated successfully", updated));
    }

    @GetMapping("/traces")
    @PreAuthorize("@supportSecurityEvaluator.canViewObservability(principal)")
    public ResponseEntity<ApiResponse<List<TraceSpanSummaryDto>>> getTraces(
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long minDurationMs,
            @RequestParam(defaultValue = "50") int limit,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<TraceSpanSummaryDto> traces = investigationService.getRecentTraces(traceId, name, status, minDurationMs, limit);
        return ResponseEntity.ok(ApiResponse.success("Recent trace spans retrieved successfully", traces));
    }

    @GetMapping("/traces/{traceId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewObservability(principal)")
    public ResponseEntity<ApiResponse<TraceInvestigationDetailDto>> getTraceDetail(
            @PathVariable String traceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        TraceInvestigationDetailDto detail = investigationService.getTraceDetail(traceId);
        return ResponseEntity.ok(ApiResponse.success("Trace investigation detail retrieved successfully", detail));
    }

    @PostMapping("/traces/simulate")
    @PreAuthorize("@supportSecurityEvaluator.canManageObservabilityConfig(principal)")
    public ResponseEntity<ApiResponse<SimulateTraceResultDto>> simulateTrace(
            @RequestBody SimulateTraceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SimulateTraceResultDto result = investigationService.simulateCorrelatedTrace(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Correlated trace simulated successfully", result));
    }

    @PostMapping("/redaction/test")
    @PreAuthorize("@supportSecurityEvaluator.canViewObservability(principal)")
    public ResponseEntity<ApiResponse<RedactionTestResponse>> testRedaction(
            @RequestBody RedactionTestRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        RedactionTestResponse response = investigationService.testRedaction(request.getText());
        return ResponseEntity.ok(ApiResponse.success("Sensitive data redaction test executed successfully", response));
    }
}

