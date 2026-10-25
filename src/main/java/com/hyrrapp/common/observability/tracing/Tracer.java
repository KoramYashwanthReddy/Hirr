package com.hyrrapp.common.observability.tracing;

import java.util.Map;

/**
 * OpenTelemetry-compatible Tracer API for creating and managing distributed spans.
 */
public interface Tracer {

    TraceSpan startSpan(String spanName);

    TraceSpan startSpan(String spanName, SpanKind kind);

    TraceSpan startSpan(String spanName, SpanKind kind, String parentTraceId, String parentSpanId);

    void endSpan(TraceSpan span);

    TracingProperties getProperties();

    SpanExporter getExporter();
}
