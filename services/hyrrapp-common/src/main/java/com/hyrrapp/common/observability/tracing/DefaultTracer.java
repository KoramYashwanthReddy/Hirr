package com.hyrrapp.common.observability.tracing;

import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

/**
 * Production implementation of Tracer with W3C ID generation, sampling, and exporter dispatch.
 */
@Component
public class DefaultTracer implements Tracer {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Getter
    private final TracingProperties properties;
    private final Sampler sampler;
    @Getter
    private final SpanExporter exporter;

    private static final Set<String> FORBIDDEN_SPAN_TAGS = Set.of(
            "password", "secret", "accesstoken", "refreshtoken",
            "authorization", "cookie", "cvv", "creditcard"
    );

    public DefaultTracer() {
        this(new TracingProperties());
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DefaultTracer(TracingProperties properties) {
        this.properties = properties != null ? properties : new TracingProperties();
        this.sampler = Sampler.probabilistic(this.properties.getSampleRate());

        if ("otlp".equalsIgnoreCase(this.properties.getExporterType())) {
            this.exporter = new OtlpHttpSpanExporter(this.properties.getOtlpEndpoint());
        } else if ("none".equalsIgnoreCase(this.properties.getExporterType())) {
            this.exporter = spans -> {};
        } else {
            this.exporter = new InMemorySpanExporter(this.properties.getInMemoryCapacity());
        }
    }

    public DefaultTracer(TracingProperties properties, SpanExporter exporter) {
        this.properties = properties != null ? properties : new TracingProperties();
        this.sampler = Sampler.probabilistic(this.properties.getSampleRate());
        this.exporter = exporter != null ? exporter : new InMemorySpanExporter(5000);
    }

    @Override
    public TraceSpan startSpan(String spanName) {
        return startSpan(spanName, SpanKind.INTERNAL, null, null);
    }

    @Override
    public TraceSpan startSpan(String spanName, SpanKind kind) {
        return startSpan(spanName, kind, null, null);
    }

    @Override
    public TraceSpan startSpan(String spanName, SpanKind kind, String explicitTraceId, String explicitParentSpanId) {
        if (!properties.isEnabled()) {
            return TraceSpan.builder()
                    .traceId(explicitTraceId != null ? explicitTraceId : generateHex(32))
                    .spanId(generateHex(16))
                    .name(spanName)
                    .kind(kind)
                    .sampled(false)
                    .build();
        }

        String traceId;
        String parentSpanId;

        if (explicitTraceId != null && !explicitTraceId.isBlank()) {
            traceId = explicitTraceId.toLowerCase();
            parentSpanId = explicitParentSpanId != null ? explicitParentSpanId.toLowerCase() : null;
        } else {
            Optional<TraceSpan> activeSpanOpt = TraceContext.currentSpan();
            if (activeSpanOpt.isPresent()) {
                TraceSpan activeSpan = activeSpanOpt.get();
                traceId = activeSpan.getTraceId();
                parentSpanId = activeSpan.getSpanId();
            } else {
                traceId = generateHex(32);
                parentSpanId = null;
            }
        }

        String spanId = generateHex(16);
        boolean sampled = sampler.shouldSample(traceId, spanName);

        TraceSpan span = TraceSpan.builder()
                .traceId(traceId)
                .spanId(spanId)
                .parentSpanId(parentSpanId)
                .name(spanName != null ? spanName : "operation")
                .kind(kind != null ? kind : SpanKind.INTERNAL)
                .startTime(Instant.now())
                .sampled(sampled)
                .build();

        // Standard Resource Attributes
        span.setAttribute("service.name", properties.getServiceName());
        span.setAttribute("deployment.environment.name", properties.getEnvironment());

        TraceContext.setCurrentSpan(span);
        return span;
    }

    @Override
    public void endSpan(TraceSpan span) {
        if (span == null) return;

        span.end();

        // Sanitize attributes if configured
        if (properties.isSanitizeAttributes()) {
            sanitizeSpanAttributes(span);
        }

        // Clean up from ThreadLocal if this span is active
        TraceContext.currentSpan().ifPresent(active -> {
            if (active.getSpanId().equals(span.getSpanId())) {
                if (span.getParentSpanId() != null) {
                    // Reset to parent span context if available or clear
                    TraceContext.setCurrentSpan(null);
                } else {
                    TraceContext.setCurrentSpan(null);
                }
            }
        });

        // Export if sampled
        if (span.isSampled() && exporter != null) {
            try {
                exporter.export(List.of(span));
            } catch (Exception ignored) {
                // Fail-safe: Exporter exceptions never disrupt execution
            }
        }
    }

    private void sanitizeSpanAttributes(TraceSpan span) {
        List<String> keysToRemove = new ArrayList<>();
        for (String key : span.getAttributes().keySet()) {
            String norm = key.toLowerCase().replace("_", "").replace("-", "");
            if (FORBIDDEN_SPAN_TAGS.contains(norm)) {
                keysToRemove.add(key);
            }
        }
        for (String k : keysToRemove) {
            span.getAttributes().remove(k);
        }
    }

    private static String generateHex(int length) {
        byte[] bytes = new byte[length / 2];
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(length);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
