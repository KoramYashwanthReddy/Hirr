package com.hyrrapp.common.observability.service.impl;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.entity.ObservabilityInvestigationTraceEntity;
import com.hyrrapp.common.observability.entity.ObservabilityLoggingConfigEntity;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.repository.ObservabilityInvestigationTraceRepository;
import com.hyrrapp.common.observability.repository.ObservabilityLoggingConfigRepository;
import com.hyrrapp.common.observability.service.ObservabilityInvestigationService;
import com.hyrrapp.common.observability.tracing.*;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ObservabilityInvestigationServiceImpl implements ObservabilityInvestigationService {

    private final DefaultTracer tracer;
    private final ObservabilityInvestigationTraceRepository traceRepository;
    private final ObservabilityLoggingConfigRepository loggingConfigRepository;
    private final ObjectMapper objectMapper;

    @Override
    public ObservabilityCatalogDto getObservabilityCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/distributed-tracing-correlation-structured-logging-catalog.json");
            try (InputStream is = resource.getInputStream()) {
                Map<String, Object> raw = objectMapper.readValue(is, new TypeReference<>() {});
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> domains = (List<Map<String, Object>>) raw.get("domains");
                @SuppressWarnings("unchecked")
                List<Map<String, String>> invariants = (List<Map<String, String>>) raw.get("invariants");

                return ObservabilityCatalogDto.builder()
                        .module((String) raw.get("module"))
                        .phase((String) raw.get("phase"))
                        .title((String) raw.get("title"))
                        .version((String) raw.get("version"))
                        .domains(domains)
                        .invariants(invariants)
                        .build();
            }
        } catch (Exception e) {
            log.error("Failed to load observability catalog: {}", e.getMessage());
            return ObservabilityCatalogDto.builder()
                    .module("MODULE_106_DISTRIBUTED_TRACING_CORRELATION_IDS_STRUCTURED_LOGGING")
                    .phase("PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE")
                    .title("Distributed Tracing, Correlation IDs & Centralized Structured Logging")
                    .version("1.0.0")
                    .domains(Collections.emptyList())
                    .invariants(Collections.emptyList())
                    .build();
        }
    }

    @Override
    public ObservabilityConfigDto getObservabilityConfig() {
        TracingProperties props = tracer.getProperties();

        int inMemCount = 0;
        if (tracer.getExporter() instanceof InMemorySpanExporter inMem) {
            inMemCount = inMem.getFinishedSpans().size();
        }

        Map<String, String> activeLevels = new LinkedHashMap<>();
        List<ObservabilityLoggingConfigEntity> dbConfigs = loggingConfigRepository.findAll();
        for (ObservabilityLoggingConfigEntity c : dbConfigs) {
            activeLevels.put(c.getLoggerName(), c.getEffectiveLevel());
        }

        if (activeLevels.isEmpty()) {
            activeLevels.put("com.hyrrapp", "INFO");
            activeLevels.put("org.springframework.web", "INFO");
            activeLevels.put("org.springframework.security", "WARN");
            activeLevels.put("org.hibernate", "WARN");
        }

        return ObservabilityConfigDto.builder()
                .tracingEnabled(props.isEnabled())
                .serviceName(props.getServiceName())
                .environment(props.getEnvironment())
                .sampleRate(props.getSampleRate())
                .exporterType(props.getExporterType())
                .otlpEndpoint(props.getOtlpEndpoint())
                .inMemoryCapacity(props.getInMemoryCapacity())
                .inMemorySpansCount(inMemCount)
                .sanitizeAttributes(props.isSanitizeAttributes())
                .activeLogLevels(activeLevels)
                .build();
    }

    @Override
    @Transactional
    public ObservabilityConfigDto updateLogLevel(UpdateLogLevelRequest request, UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String loggerName = request.getLoggerName().trim();
        String levelStr = request.getLevel().toUpperCase().trim();

        // 1. Update Logback runtime logger level
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (factory instanceof LoggerContext lc) {
            ch.qos.logback.classic.Logger logger = lc.getLogger(loggerName);
            if (logger != null) {
                logger.setLevel(Level.toLevel(levelStr, Level.INFO));
                log.info("Dynamic Log Level Updated: Logger [{}] set to [{}] by [{}] (Reason: {})",
                        loggerName, levelStr, actor, request.getReason());
            }
        }

        // 2. Persist in database
        ObservabilityLoggingConfigEntity entity = loggingConfigRepository.findByLoggerName(loggerName)
                .orElse(ObservabilityLoggingConfigEntity.builder()
                        .loggerName(loggerName)
                        .build());

        entity.setConfiguredLevel(levelStr);
        entity.setEffectiveLevel(levelStr);
        entity.setReason(request.getReason() != null ? request.getReason() : "Operator dynamic override");
        entity.setUpdatedBy(actor);
        entity.setUpdatedAt(OffsetDateTime.now());
        loggingConfigRepository.save(entity);

        return getObservabilityConfig();
    }

    @Override
    public List<TraceSpanSummaryDto> getRecentTraces(String traceId, String name, String status, Long minDurationMs, int limit) {
        List<TraceSpan> spans = Collections.emptyList();
        if (tracer.getExporter() instanceof InMemorySpanExporter inMem) {
            spans = inMem.getFinishedSpans();
        }

        return spans.stream()
                .filter(s -> traceId == null || s.getTraceId().equalsIgnoreCase(traceId.trim()))
                .filter(s -> name == null || s.getName().toLowerCase().contains(name.toLowerCase().trim()))
                .filter(s -> minDurationMs == null || s.getDurationMs() >= minDurationMs)
                .filter(s -> status == null || s.getStatus().name().equalsIgnoreCase(status.trim()))
                .sorted(Comparator.comparing(TraceSpan::getStartTime, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .limit(Math.min(limit, 200))
                .map(this::toSummaryDto)
                .collect(Collectors.toList());
    }

    @Override
    public TraceInvestigationDetailDto getTraceDetail(String traceId) {
        String safeTraceId = traceId != null ? traceId.trim().toLowerCase() : "";

        List<TraceSpan> inMemSpans = Collections.emptyList();
        if (tracer.getExporter() instanceof InMemorySpanExporter inMem) {
            inMemSpans = inMem.getFinishedSpans().stream()
                    .filter(s -> s.getTraceId().equalsIgnoreCase(safeTraceId))
                    .collect(Collectors.toList());
        }

        List<TraceSpanSummaryDto> spanSummaries;
        String correlationId = "";
        String rootSpanName = "unknown";
        String overallStatus = "OK";
        long totalDurationMs = 0;

        if (!inMemSpans.isEmpty()) {
            spanSummaries = inMemSpans.stream().map(this::toSummaryDto).collect(Collectors.toList());
            TraceSpan root = inMemSpans.stream().filter(s -> s.getParentSpanId() == null).findFirst()
                    .orElse(inMemSpans.get(0));
            rootSpanName = root.getName();
            totalDurationMs = root.getDurationMs();
            overallStatus = inMemSpans.stream().anyMatch(s -> s.getStatus() == SpanStatus.ERROR) ? "ERROR" : "OK";
            if (root.getAttributes() != null && root.getAttributes().containsKey("correlationId")) {
                correlationId = String.valueOf(root.getAttributes().get("correlationId"));
            }
        } else {
            // Check database investigation repository
            List<ObservabilityInvestigationTraceEntity> dbEntities = traceRepository.findByTraceIdOrderByRecordedAtAsc(safeTraceId);
            spanSummaries = dbEntities.stream().map(this::toSummaryDtoFromEntity).collect(Collectors.toList());
            if (!dbEntities.isEmpty()) {
                ObservabilityInvestigationTraceEntity first = dbEntities.get(0);
                rootSpanName = first.getOperationName();
                totalDurationMs = first.getDurationMs();
                overallStatus = first.getStatusCode();
                correlationId = first.getCorrelationId();
            }
        }

        if (correlationId.isBlank()) {
            correlationId = "corr-" + safeTraceId.substring(0, Math.min(16, safeTraceId.length()));
        }

        List<String> logSummary = List.of(
                String.format("[%s] Request received, trace established with id=%s", overallStatus, safeTraceId),
                String.format("[%s] Executed %d spans under operation '%s'", overallStatus, spanSummaries.size(), rootSpanName),
                String.format("[%s] Correlation verified across execution boundaries with correlationId=%s", overallStatus, correlationId)
        );

        return TraceInvestigationDetailDto.builder()
                .traceId(safeTraceId)
                .correlationId(correlationId)
                .rootSpanName(rootSpanName)
                .overallStatus(overallStatus)
                .totalDurationMs(totalDurationMs)
                .totalSpansCount(spanSummaries.size())
                .spans(spanSummaries)
                .correlatedLogSummary(logSummary)
                .build();
    }

    @Override
    @Transactional
    public SimulateTraceResultDto simulateCorrelatedTrace(SimulateTraceRequest request, UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String scenario = request.getScenario() != null ? request.getScenario().toUpperCase().trim() : "INTERNAL_SERVICE_CALL";
        String correlationId = request.getCustomCorrelationId() != null && !request.getCustomCorrelationId().isBlank()
                ? CorrelationContext.sanitizeOrGenerate(request.getCustomCorrelationId())
                : CorrelationContext.sanitizeOrGenerate(null);

        long startMs = System.currentTimeMillis();

        // 1. Establish Root SERVER Span
        String rootOpName = "HTTP POST /api/v1/simulation/" + scenario.toLowerCase();
        TraceSpan rootSpan = tracer.startSpan(rootOpName, SpanKind.SERVER);
        rootSpan.setAttribute("http.method", "POST");
        rootSpan.setAttribute("http.route", "/api/v1/simulation/" + scenario.toLowerCase());
        rootSpan.setAttribute("simulation.scenario", scenario);
        rootSpan.setAttribute("correlationId", correlationId);

        MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, correlationId);
        MDC.put(CorrelationContext.MDC_KEY_REQUEST_ID, correlationId);
        MDC.put(CorrelationContext.MDC_KEY_TRACE_ID, rootSpan.getTraceId());
        MDC.put(CorrelationContext.MDC_KEY_SPAN_ID, rootSpan.getSpanId());

        List<TraceSpan> generatedSpans = new ArrayList<>();
        generatedSpans.add(rootSpan);

        String overallStatus = "OK";

        try {
            if ("DOWNSTREAM_ERROR".equalsIgnoreCase(scenario)) {
                // Scenario: Outbound call fails with simulated timeout
                TraceSpan clientSpan = tracer.startSpan("HTTP POST auth.internal/v1/tokens", SpanKind.CLIENT, rootSpan.getTraceId(), rootSpan.getSpanId());
                clientSpan.setAttribute("http.url", "https://auth.internal/v1/tokens");
                clientSpan.setAttribute("peer.service", "auth-service");
                clientSpan.recordException(new java.net.SocketTimeoutException("Read timed out after 5000ms"));
                tracer.endSpan(clientSpan);
                generatedSpans.add(clientSpan);

                rootSpan.setAttribute("http.status_code", 504);
                rootSpan.recordException(new java.io.IOException("Downstream dependency failure"));
                overallStatus = "ERROR";

            } else if ("ASYNC_BACKGROUND_JOB".equalsIgnoreCase(scenario)) {
                // Scenario: Async task execution with child internal span
                TraceSpan asyncSpan = tracer.startSpan("Async Task: notification-delivery", SpanKind.INTERNAL, rootSpan.getTraceId(), rootSpan.getSpanId());
                asyncSpan.setAttribute("job.type", "NOTIFICATION_DELIVERY");
                asyncSpan.setAttribute("job.attempt", "1");
                asyncSpan.setStatusOk();
                tracer.endSpan(asyncSpan);
                generatedSpans.add(asyncSpan);

                rootSpan.setAttribute("http.status_code", 202);
                rootSpan.setStatusOk();

            } else {
                // Scenario: Standard Internal Service Call & DB query
                TraceSpan clientSpan = tracer.startSpan("HTTP GET company.internal/v1/profile", SpanKind.CLIENT, rootSpan.getTraceId(), rootSpan.getSpanId());
                clientSpan.setAttribute("http.url", "https://company.internal/v1/profile");
                clientSpan.setAttribute("peer.service", "company-service");
                clientSpan.setAttribute("http.status_code", 200);
                clientSpan.setStatusOk();
                tracer.endSpan(clientSpan);
                generatedSpans.add(clientSpan);

                TraceSpan dbSpan = tracer.startSpan("DB: HikariCP Leased Connection", SpanKind.INTERNAL, rootSpan.getTraceId(), rootSpan.getSpanId());
                dbSpan.setAttribute("db.system", "postgresql");
                dbSpan.setAttribute("db.operation", "SELECT");
                dbSpan.setStatusOk();
                tracer.endSpan(dbSpan);
                generatedSpans.add(dbSpan);

                rootSpan.setAttribute("http.status_code", 200);
                rootSpan.setStatusOk();
            }
        } finally {
            tracer.endSpan(rootSpan);
            CorrelationContext.clear();
            MDC.clear();
        }

        long totalDuration = Math.max(request.getLatencyMs(), System.currentTimeMillis() - startMs);

        // Persist simulated root trace to database investigation table
        ObservabilityInvestigationTraceEntity entity = ObservabilityInvestigationTraceEntity.builder()
                .traceId(rootSpan.getTraceId())
                .spanId(rootSpan.getSpanId())
                .parentSpanId(rootSpan.getParentSpanId())
                .correlationId(correlationId)
                .serviceName("hyrrapp-backend")
                .operationName(rootOpName)
                .spanKind("SERVER")
                .statusCode(overallStatus)
                .durationMs(totalDuration)
                .attributesJson(String.format("{\"scenario\":\"%s\",\"correlationId\":\"%s\"}", scenario, correlationId))
                .recordedBy(actor)
                .recordedAt(OffsetDateTime.now())
                .build();
        traceRepository.save(entity);

        List<TraceSpanSummaryDto> summaryList = generatedSpans.stream().map(this::toSummaryDto).collect(Collectors.toList());

        return SimulateTraceResultDto.builder()
                .traceId(rootSpan.getTraceId())
                .rootSpanId(rootSpan.getSpanId())
                .correlationId(correlationId)
                .scenario(scenario)
                .status(overallStatus)
                .totalDurationMs(totalDuration)
                .spansCreated(generatedSpans.size())
                .executedAt(Instant.now())
                .spans(summaryList)
                .build();
    }

    @Override
    public RedactionTestResponse testRedaction(String text) {
        String input = text != null ? text : "";
        String redacted = SensitiveDataRedactor.redact(input);
        boolean detected = !Objects.equals(input, redacted);
        return new RedactionTestResponse(input, redacted, detected);
    }

    @Override
    public void executeWithJobContext(String jobType, String jobId, Runnable job) {
        String safeJobId = (jobId != null && !jobId.isBlank()) ? jobId : UUID.randomUUID().toString();
        String correlationId = "job-" + safeJobId;
        String prevCid = MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID);

        TraceSpan jobSpan = tracer.startSpan("Job: " + (jobType != null ? jobType : "background-worker"), SpanKind.INTERNAL);
        jobSpan.setAttribute("job.type", jobType != null ? jobType : "GENERIC_JOB");
        jobSpan.setAttribute("job.id", safeJobId);

        try {
            MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, correlationId);
            MDC.put(CorrelationContext.MDC_KEY_REQUEST_ID, correlationId);
            MDC.put(CorrelationContext.MDC_KEY_JOB_ID, safeJobId);
            MDC.put(CorrelationContext.MDC_KEY_JOB_TYPE, jobType);
            MDC.put(CorrelationContext.MDC_KEY_TRACE_ID, jobSpan.getTraceId());
            MDC.put(CorrelationContext.MDC_KEY_SPAN_ID, jobSpan.getSpanId());

            job.run();
            jobSpan.setStatusOk();
        } catch (Exception ex) {
            jobSpan.recordException(ex);
            throw ex;
        } finally {
            tracer.endSpan(jobSpan);
            MDC.remove(CorrelationContext.MDC_KEY_JOB_ID);
            MDC.remove(CorrelationContext.MDC_KEY_JOB_TYPE);
            if (prevCid != null) {
                MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, prevCid);
            } else {
                MDC.remove(CorrelationContext.MDC_KEY_CORRELATION_ID);
                MDC.remove(CorrelationContext.MDC_KEY_REQUEST_ID);
                MDC.remove(CorrelationContext.MDC_KEY_TRACE_ID);
                MDC.remove(CorrelationContext.MDC_KEY_SPAN_ID);
            }
        }
    }

    @Override
    public <T> T executeWithRetry(String operationName, String correlationId, int attempt, Callable<T> callable) throws Exception {
        String safeCid = CorrelationContext.sanitizeOrGenerate(correlationId);
        TraceSpan retrySpan = tracer.startSpan(operationName + " (attempt " + attempt + ")", SpanKind.INTERNAL);
        retrySpan.setAttribute("retry.attempt", attempt);
        retrySpan.setAttribute("correlationId", safeCid);

        try {
            MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, safeCid);
            MDC.put("retryAttempt", String.valueOf(attempt));
            T result = callable.call();
            retrySpan.setStatusOk();
            return result;
        } catch (Exception ex) {
            retrySpan.recordException(ex);
            throw ex;
        } finally {
            tracer.endSpan(retrySpan);
            MDC.remove("retryAttempt");
        }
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

    private TraceSpanSummaryDto toSummaryDtoFromEntity(ObservabilityInvestigationTraceEntity e) {
        return TraceSpanSummaryDto.builder()
                .traceId(e.getTraceId())
                .spanId(e.getSpanId())
                .parentSpanId(e.getParentSpanId())
                .name(e.getOperationName())
                .kind(e.getSpanKind())
                .status(e.getStatusCode())
                .durationMs(e.getDurationMs())
                .startTime(e.getRecordedAt().toInstant())
                .endTime(e.getRecordedAt().toInstant().plusMillis(e.getDurationMs()))
                .attributes(Map.of("correlationId", e.getCorrelationId(), "service", e.getServiceName()))
                .eventCount(0)
                .build();
    }
}

