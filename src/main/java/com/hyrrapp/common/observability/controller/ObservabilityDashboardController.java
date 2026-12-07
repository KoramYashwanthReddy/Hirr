package com.hyrrapp.common.observability.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.observability.alert.AlertEvaluationEngine;
import com.hyrrapp.common.observability.alert.AlertEvent;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.metrics.HttpRequestObservabilityMetrics;
import com.hyrrapp.common.observability.tracing.*;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping({"/api/v1/observability", "/api/super-admin/observability"})
@RequiredArgsConstructor
public class ObservabilityDashboardController {

    private final HyrrAppObservabilityHealthIndicator healthIndicator;
    private final AlertEvaluationEngine alertEvaluationEngine;
    private final DefaultTracer tracer;
    private final HttpRequestObservabilityMetrics httpRequestMetrics;
    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<OutboxEventRepository> outboxRepositoryProvider;

    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<ObservabilityHealthSummaryDto>> getHealthSummary() {
        Health health = healthIndicator.health();
        Map<String, Object> details = health.getDetails();

        int inMemSpans = 0;
        if (tracer.getExporter() instanceof InMemorySpanExporter inMem) {
            inMemSpans = inMem.getFinishedSpans().size();
        }

        ObservabilityHealthSummaryDto dto = ObservabilityHealthSummaryDto.builder()
                .status(health.getStatus().getCode())
                .timestamp(Instant.now())
                .databaseStatus(String.valueOf(details.getOrDefault("databaseConnectivity", "UNKNOWN")))
                .cacheSubsystem(String.valueOf(details.getOrDefault("cacheSubsystem", "UNKNOWN")))
                .tracingStatus(tracer.getProperties().isEnabled() ? "ENABLED" : "DISABLED")
                .traceExporter(tracer.getProperties().getExporterType())
                .traceSampleRate(tracer.getProperties().getSampleRate())
                .inMemorySpansCount(inMemSpans)
                .activeAlertsCount(alertEvaluationEngine.getActiveAlerts().size())
                .totalAlertRulesCount(alertEvaluationEngine.getRegisteredRules().size())
                .details(details)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Observability health status retrieved successfully", dto));
    }

    @GetMapping("/metrics/summary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<ObservabilityMetricsSummaryDto>> getMetricsSummary() {
        MeterRegistry registry = httpRequestMetrics.getMeterRegistry();

        long requestsTotal = 0;
        long errorsTotal = 0;
        double p95Ms = 0.0;

        if (registry != null) {
            var reqSearch = registry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_REQUESTS_TOTAL);
            if (reqSearch != null) {
                requestsTotal = (long) reqSearch.counters().stream().mapToDouble(Counter::count).sum();
            }
            var errSearch = registry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_ERRORS_TOTAL);
            if (errSearch != null) {
                errorsTotal = (long) errSearch.counters().stream().mapToDouble(Counter::count).sum();
            }
            var timerSearch = registry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_REQUEST_DURATION_ALL);
            if (timerSearch != null) {
                Optional<Timer> timer = timerSearch.timers().stream().findFirst();
                if (timer.isPresent() && timer.get().count() > 0) {
                    for (var percentile : timer.get().takeSnapshot().percentileValues()) {
                        if (percentile.percentile() == 0.95) {
                            p95Ms = percentile.value(TimeUnit.MILLISECONDS);
                        }
                    }
                }
            }
        }

        double errorRate = requestsTotal > 0 ? ((double) errorsTotal / requestsTotal) * 100.0 : 0.0;

        Runtime rt = Runtime.getRuntime();
        long heapTotal = rt.totalMemory();
        long heapFree = rt.freeMemory();
        long heapUsed = heapTotal - heapFree;
        long heapMax = rt.maxMemory();
        double heapUsedPercent = heapMax > 0 ? ((double) heapUsed / heapMax) * 100.0 : 0.0;
        int threads = ManagementFactory.getThreadMXBean().getThreadCount();

        int dbActive = 0;
        int dbMax = 20;
        DataSource ds = dataSourceProvider.getIfAvailable();
        if (ds instanceof HikariDataSource hikari) {
            dbMax = hikari.getMaximumPoolSize();
            if (hikari.getHikariPoolMXBean() != null) {
                dbActive = hikari.getHikariPoolMXBean().getActiveConnections();
            }
        }
        double dbPoolUtil = dbMax > 0 ? ((double) dbActive / dbMax) * 100.0 : 0.0;

        long outboxLag = 0;
        OutboxEventRepository outboxRepo = outboxRepositoryProvider.getIfAvailable();
        if (outboxRepo != null) {
            try {
                outboxLag = outboxRepo.count();
            } catch (Exception ignored) {
            }
        }

        ObservabilityMetricsSummaryDto dto = ObservabilityMetricsSummaryDto.builder()
                .timestamp(Instant.now())
                .httpRequestsTotal(requestsTotal)
                .httpErrorsTotal(errorsTotal)
                .errorRatePercent(Math.round(errorRate * 100.0) / 100.0)
                .p95LatencyMs(Math.round(p95Ms * 10.0) / 10.0)
                .jvmHeapUsedBytes(heapUsed)
                .jvmHeapMaxBytes(heapMax)
                .jvmHeapUsedPercent(Math.round(heapUsedPercent * 10.0) / 10.0)
                .jvmThreadCount(threads)
                .dbActiveConnections(dbActive)
                .dbMaxConnections(dbMax)
                .dbPoolUtilizationPercent(Math.round(dbPoolUtil * 10.0) / 10.0)
                .redisOperationsTotal(0L)
                .redisFallbackActive(false)
                .outboxEventsLag(outboxLag)
                .activeAlertsCount(alertEvaluationEngine.getActiveAlerts().size())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Observability metrics summary retrieved successfully", dto));
    }

    @GetMapping("/traces/recent")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<TraceSpanSummaryDto>>> getRecentTraces(
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long minDurationMs,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "50") int limit) {

        List<TraceSpan> spans = Collections.emptyList();
        if (tracer.getExporter() instanceof InMemorySpanExporter inMem) {
            spans = inMem.getFinishedSpans();
        }

        List<TraceSpanSummaryDto> results = spans.stream()
                .filter(s -> traceId == null || s.getTraceId().equalsIgnoreCase(traceId.trim()))
                .filter(s -> name == null || s.getName().toLowerCase().contains(name.toLowerCase().trim()))
                .filter(s -> minDurationMs == null || s.getDurationMs() >= minDurationMs)
                .filter(s -> status == null || s.getStatus().name().equalsIgnoreCase(status.trim()))
                .sorted(Comparator.comparing(TraceSpan::getStartTime, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .limit(Math.min(limit, 200))
                .map(this::toSummaryDto)
                .collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success("Recent trace spans retrieved successfully", results));
    }

    @GetMapping("/alerts/active")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<AlertEvent>>> getActiveAlerts() {
        return ResponseEntity.ok(ApiResponse.success("Active alerts retrieved successfully", alertEvaluationEngine.getActiveAlerts()));
    }

    @GetMapping("/alerts/history")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<AlertEvent>>> getAlertHistory() {
        return ResponseEntity.ok(ApiResponse.success("Alert history retrieved successfully", alertEvaluationEngine.getAlertHistory()));
    }

    @PostMapping("/alerts/evaluate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<AlertEvent>> evaluateMetricAlert(@RequestBody AlertEvaluationRequest request) {
        Optional<AlertEvent> event = alertEvaluationEngine.evaluateMetric(request.getMetricName(), request.getValue());
        return ResponseEntity.ok(ApiResponse.success("Alert evaluation evaluated", event.orElse(null)));
    }

    @PostMapping("/redaction/test")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<RedactionTestResponse>> testRedaction(@RequestBody RedactionTestRequest request) {
        String input = request.getText() != null ? request.getText() : "";
        String redacted = SensitiveDataRedactor.redact(input);
        boolean detected = !Objects.equals(input, redacted);
        RedactionTestResponse response = new RedactionTestResponse(input, redacted, detected);
        return ResponseEntity.ok(ApiResponse.success("Redaction test executed successfully", response));
    }

    private TraceSpanSummaryDto toSummaryDto(TraceSpan span) {
        Map<String, Object> sanitizedAttrs = new HashMap<>();
        if (span.getAttributes() != null) {
            span.getAttributes().forEach((k, v) -> {
                if (v instanceof String str) {
                    sanitizedAttrs.put(k, SensitiveDataRedactor.redact(str));
                } else {
                    sanitizedAttrs.put(k, v);
                }
            });
        }

        return TraceSpanSummaryDto.builder()
                .traceId(span.getTraceId())
                .spanId(span.getSpanId())
                .parentSpanId(span.getParentSpanId())
                .name(span.getName())
                .kind(span.getKind() != null ? span.getKind().name() : "INTERNAL")
                .status(span.getStatus() != null ? span.getStatus().name() : "OK")
                .durationMs(span.getDurationMs())
                .startTime(span.getStartTime())
                .endTime(span.getEndTime())
                .attributes(sanitizedAttrs)
                .eventCount(span.getEvents() != null ? span.getEvents().size() : 0)
                .build();
    }
}

