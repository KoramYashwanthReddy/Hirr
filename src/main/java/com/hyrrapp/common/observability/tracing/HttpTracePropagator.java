package com.hyrrapp.common.observability.tracing;

import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.config.CorrelationContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Propagator for HTTP boundaries supporting W3C traceparent, B3 headers, and sanitized correlation IDs.
 */
public class HttpTracePropagator {

    public static final String B3_TRACE_ID = "X-B3-TraceId";
    public static final String B3_SPAN_ID = "X-B3-SpanId";
    public static final String B3_SAMPLED = "X-B3-Sampled";

    private static final Pattern SAFE_CORRELATION_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9\\-_]{4,64}$");

    /**
     * Extracts W3CTraceContext from an incoming HttpServletRequest.
     * Prefers W3C traceparent, falling back to B3 headers or generating a fresh context.
     */
    public static W3CTraceContext extract(HttpServletRequest request) {
        if (request == null) {
            return W3CTraceContext.parseOrGenerate(null);
        }

        // 1. Check W3C traceparent
        String traceparent = request.getHeader(W3CTraceContext.HEADER_TRACEPARENT);
        if (traceparent != null && !traceparent.isBlank()) {
            return W3CTraceContext.parseOrGenerate(traceparent);
        }

        // 2. Check B3 headers fallback
        String b3TraceId = request.getHeader(B3_TRACE_ID);
        String b3SpanId = request.getHeader(B3_SPAN_ID);
        if (b3TraceId != null && !b3TraceId.isBlank()) {
            String normTraceId = padTo32Hex(b3TraceId.trim());
            String normSpanId = (b3SpanId != null && !b3SpanId.isBlank())
                    ? padTo16Hex(b3SpanId.trim())
                    : normTraceId.substring(normTraceId.length() - 16);
            return W3CTraceContext.of(normTraceId, normSpanId);
        }

        // 3. Generate fresh
        return W3CTraceContext.parseOrGenerate(null);
    }

    /**
     * Extracts and sanitizes correlation ID from request.
     */
    public static String extractCorrelationId(HttpServletRequest request) {
        if (request == null) return CorrelationContext.sanitizeOrGenerate(null);

        String cid = request.getHeader(CorrelationContext.HEADER_CORRELATION_ID);
        if (cid == null || cid.isBlank()) {
            cid = request.getHeader(CorrelationContext.HEADER_REQUEST_ID);
        }
        return sanitizeCorrelationId(cid);
    }

    /**
     * Sanitizes correlation ID, rejecting log injection characters or excessive lengths.
     */
    public static String sanitizeCorrelationId(String id) {
        if (id != null) {
            String trimmed = id.trim();
            // Disallow CR, LF or control chars to prevent log injection
            if (!trimmed.contains("\n") && !trimmed.contains("\r") && SAFE_CORRELATION_ID_PATTERN.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return CorrelationContext.sanitizeOrGenerate(null);
    }

    /**
     * Injects trace context and correlation ID into outbound HTTP headers.
     */
    public static void inject(HttpHeaders headers, W3CTraceContext context, String correlationId) {
        if (headers == null) return;

        if (context != null) {
            headers.set(W3CTraceContext.HEADER_TRACEPARENT, context.toTraceparentHeader());
        }
        if (correlationId != null && !correlationId.isBlank()) {
            headers.set(CorrelationContext.HEADER_CORRELATION_ID, correlationId);
            headers.set(CorrelationContext.HEADER_REQUEST_ID, correlationId);
        }
    }

    private static String padTo32Hex(String hex) {
        if (hex.length() >= 32) return hex.substring(0, 32);
        return "0".repeat(32 - hex.length()) + hex;
    }

    private static String padTo16Hex(String hex) {
        if (hex.length() >= 16) return hex.substring(0, 16);
        return "0".repeat(16 - hex.length()) + hex;
    }
}
