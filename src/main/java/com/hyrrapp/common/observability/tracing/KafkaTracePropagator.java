package com.hyrrapp.common.observability.tracing;

import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.config.CorrelationContext;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Propagates W3C Trace Context and Correlation identifiers across Kafka message headers (Module 23).
 */
public class KafkaTracePropagator {

    public static final String HEADER_TRACEPARENT = "traceparent";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-ID";
    public static final String HEADER_CAUSATION_ID = "X-Causation-ID";

    /**
     * Injects trace context and correlation ID into a String-based header map.
     */
    public static void inject(W3CTraceContext context, Map<String, String> headers, String correlationId) {
        if (headers == null) return;

        if (context != null) {
            headers.put(HEADER_TRACEPARENT, context.toTraceparentHeader());
        }
        if (correlationId != null && !correlationId.isBlank()) {
            headers.put(HEADER_CORRELATION_ID, correlationId);
        }
    }

    /**
     * Injects active TraceSpan into headers.
     */
    public static void inject(TraceSpan span, Map<String, String> headers, String correlationId) {
        if (headers == null) return;

        if (span != null) {
            String traceparent = String.format("00-%s-%s-01", span.getTraceId(), span.getSpanId());
            headers.put(HEADER_TRACEPARENT, traceparent);
        }
        if (correlationId != null && !correlationId.isBlank()) {
            headers.put(HEADER_CORRELATION_ID, correlationId);
        }
    }

    /**
     * Extracts W3CTraceContext from Kafka message headers.
     */
    public static W3CTraceContext extract(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return W3CTraceContext.parseOrGenerate(null);
        }

        String traceparent = headers.get(HEADER_TRACEPARENT);
        if (traceparent == null || traceparent.isBlank()) {
            traceparent = headers.get(HEADER_TRACEPARENT.toUpperCase());
        }

        return W3CTraceContext.parseOrGenerate(traceparent);
    }

    /**
     * Extracts correlation ID from Kafka message headers.
     */
    public static String extractCorrelationId(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return CorrelationContext.sanitizeOrGenerate(null);
        }

        String cid = headers.get(HEADER_CORRELATION_ID);
        if (cid == null || cid.isBlank()) {
            cid = headers.get(CorrelationContext.HEADER_REQUEST_ID);
        }
        return HttpTracePropagator.sanitizeCorrelationId(cid);
    }
}
