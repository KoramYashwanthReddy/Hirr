package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.observability.alert.AlertEvaluationEngine;
import com.hyrrapp.common.observability.alert.AlertEvent;
import com.hyrrapp.common.observability.alert.AlertRule;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.tracing.InMemorySpanExporter;
import com.hyrrapp.common.observability.tracing.TraceSpan;
import com.hyrrapp.common.observability.tracing.Tracer;
import com.hyrrapp.notification.health.NotificationDeliveryHealthIndicator;
import com.hyrrapp.notification.observability.NotificationObservabilityMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Module 34: Administrative Observability, Telemetry & Health Controller.
 * Provides unified operational insight into notification service health, metrics, traces, and alert evaluations.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/api/admin/observability", "/api/v1/admin/observability"})
public class AdminNotificationObservabilityController {

    private final NotificationDeliveryHealthIndicator healthIndicator;
    private final NotificationObservabilityMetrics notificationMetrics;
    private final AlertEvaluationEngine alertEngine;
    private final Tracer tracer;

    /**
     * Aggregated Observability Health Summary.
     */
    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<ObservabilityHealthSummaryDto>> getHealthSummary() {
        Health health = healthIndicator.health();
        Map<String, Object> details = health.getDetails();

        ObservabilityHealthSummaryDto summary = ObservabilityHealthSummaryDto.builder()
                .status(health.getStatus().getCode())
                .timestamp(Instant.now())
                .databaseStatus(String.valueOf(details.getOrDefault("databaseConnectivity", "UNKNOWN")))
                .cacheSubsystem(String.valueOf(details.getOrDefault("redisConnectivity", "NOT_CONFIGURED")))
                .tracingStatus(String.valueOf(details.getOrDefault("w3cTracing", "UNKNOWN")))
                .traceExporter(tracer != null && tracer.getProperties() != null ? tracer.getProperties().getExporterType() : "in-memory")
                .traceSampleRate(tracer != null && tracer.getProperties() != null ? tracer.getProperties().getSampleRate() : 1.0)
                .inMemorySpansCount(tracer != null && tracer.getExporter() instanceof InMemorySpanExporter mem ? mem.getFinishedSpans().size() : 0)
                .activeAlertsCount(alertEngine.getActiveAlerts().size())
                .totalAlertRulesCount(alertEngine.getRegisteredRules().size())
                .details(details)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Observability health summary retrieved successfully", summary));
    }

    /**
     * Metrics Snapshot.
     */
    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMetricsSnapshot() {
        MeterRegistry registry = notificationMetrics.getMeterRegistry();
        Map<String, Object> metricsMap = new HashMap<>();

        metricsMap.put("service", "hyrrapp-notification-service");
        metricsMap.put("registeredMetersCount", registry.getMeters().size());

        // Extract key counters safely
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_ACCEPTED, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_PROCESSED, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_SUPPRESSED, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_DUPLICATES, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_RETRIED, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_EMAIL_ATTEMPTS, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_EMAIL_FAILURES, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_EVENTS_CONSUMED, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_EVENTS_FAILURES, metricsMap);
        extractCounter(registry, NotificationObservabilityMetrics.METRIC_AUTOMATION_EXECUTIONS, metricsMap);

        return ResponseEntity.ok(ApiResponse.success("Notification service metrics snapshot retrieved", metricsMap));
    }

    /**
     * Alert Rules and Active Alerts.
     */
    @GetMapping("/alerts")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getAlertsOverview() {
        Map<String, Object> result = new HashMap<>();
        result.put("registeredRules", alertEngine.getRegisteredRules());
        result.put("activeAlerts", alertEngine.getActiveAlerts());
        result.put("alertHistoryCount", alertEngine.getAlertHistory().size());

        return ResponseEntity.ok(ApiResponse.success("Alerting overview retrieved successfully", result));
    }

    /**
     * Evaluates a metric against registered alert rules.
     */
    @PostMapping("/alerts/evaluate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<AlertEvent>> evaluateMetricAlert(@RequestBody AlertEvaluationRequest request) {
        if (request == null || request.getMetricName() == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("metricName is required"));
        }

        Optional<AlertEvent> eventOpt = alertEngine.evaluateMetric(request.getMetricName(), request.getValue());
        AlertEvent event = eventOpt.orElseGet(() -> AlertEvent.builder()
                .ruleName("NO_ALERT_BREACHED")
                .currentMetricValue(request.getValue())
                .status("NORMAL")
                .build());

        return ResponseEntity.ok(ApiResponse.success("Metric alert evaluated", event));
    }

    /**
     * Diagnostic sandbox endpoint to test sensitive data redaction.
     */
    @PostMapping("/redaction-test")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<RedactionTestResponse>> testRedaction(@RequestBody RedactionTestRequest request) {
        String input = request != null ? request.getText() : "";
        String redacted = SensitiveDataRedactor.redact(input);
        boolean detected = !Objects.equals(input, redacted);

        RedactionTestResponse response = RedactionTestResponse.builder()
                .original(input)
                .redacted(redacted)
                .redactionDetected(detected)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Redaction test evaluated", response));
    }

    /**
     * Returns recent distributed trace spans.
     */
    @GetMapping("/traces")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<List<TraceSpanSummaryDto>>> getRecentTraces(
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) String spanName,
            @RequestParam(defaultValue = "20") int limit) {

        List<TraceSpan> spans = Collections.emptyList();
        if (tracer.getExporter() instanceof InMemorySpanExporter memExporter) {
            if (traceId != null && !traceId.isBlank()) {
                spans = memExporter.findSpansByTraceId(traceId);
            } else if (spanName != null && !spanName.isBlank()) {
                spans = memExporter.findSpansByName(spanName);
            } else {
                spans = memExporter.getFinishedSpans();
            }
        }

        List<TraceSpanSummaryDto> dtos = spans.stream()
                .limit(Math.min(limit, 100))
                .map(span -> TraceSpanSummaryDto.builder()
                        .traceId(span.getTraceId())
                        .spanId(span.getSpanId())
                        .parentSpanId(span.getParentSpanId())
                        .name(span.getName())
                        .kind(span.getKind() != null ? span.getKind().name() : "INTERNAL")
                        .status(span.getStatus() != null ? span.getStatus().name() : "OK")
                        .durationMs(span.getDurationMs())
                        .startTime(span.getStartTime())
                        .attributes(span.getAttributes())
                        .build())
                .collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success("Recent distributed trace spans retrieved", dtos));
    }

    private void extractCounter(MeterRegistry registry, String metricName, Map<String, Object> targetMap) {
        try {
            var search = registry.find(metricName).counters();
            double total = search.stream().mapToDouble(io.micrometer.core.instrument.Counter::count).sum();
            targetMap.put(metricName, total);
        } catch (Exception ex) {
            targetMap.put(metricName, 0.0);
        }
    }
}
