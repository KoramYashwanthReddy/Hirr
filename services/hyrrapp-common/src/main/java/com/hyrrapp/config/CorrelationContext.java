package com.hyrrapp.config;

import org.slf4j.MDC;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Enterprise correlation and trace context manager for HTTP requests,
 * asynchronous tasks, background jobs, and event processing.
 */
public final class CorrelationContext {

    public static final String MDC_KEY_REQUEST_ID = "requestId";
    public static final String MDC_KEY_CORRELATION_ID = "correlationId";
    public static final String MDC_KEY_TRACE_ID = "traceId";
    public static final String MDC_KEY_SPAN_ID = "spanId";
    public static final String MDC_KEY_USER_EMAIL = "userEmail";
    public static final String MDC_KEY_JOB_ID = "jobId";
    public static final String MDC_KEY_JOB_TYPE = "jobType";

    public static final String HEADER_REQUEST_ID = "X-Request-ID";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-ID";
    public static final String HEADER_TRACEPARENT = "traceparent";

    private static final Pattern SAFE_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9\\-_]{8,64}$");

    private CorrelationContext() {
        // utility class
    }

    public static String sanitizeOrGenerate(String id) {
        if (id != null) {
            String trimmed = id.trim();
            if (SAFE_ID_PATTERN.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return UUID.randomUUID().toString();
    }

    public static String getCorrelationId() {
        String cid = MDC.get(MDC_KEY_CORRELATION_ID);
        if (cid != null && !cid.isBlank()) {
            return cid;
        }
        String rid = MDC.get(MDC_KEY_REQUEST_ID);
        return (rid != null && !rid.isBlank()) ? rid : "";
    }

    public static String getRequestId() {
        String rid = MDC.get(MDC_KEY_REQUEST_ID);
        return (rid != null && !rid.isBlank()) ? rid : getCorrelationId();
    }

    public static String getTraceId() {
        String tid = MDC.get(MDC_KEY_TRACE_ID);
        return (tid != null && !tid.isBlank()) ? tid : "";
    }

    public static String getSpanId() {
        String sid = MDC.get(MDC_KEY_SPAN_ID);
        return (sid != null && !sid.isBlank()) ? sid : "";
    }

    public static String getTraceparent() {
        String tid = getTraceId();
        String sid = getSpanId();
        if (!tid.isBlank() && !sid.isBlank()) {
            return String.format("00-%s-%s-01", tid, sid);
        }
        return "";
    }

    public static void setCorrelationId(String id) {
        String safeId = sanitizeOrGenerate(id);
        MDC.put(MDC_KEY_CORRELATION_ID, safeId);
        MDC.put(MDC_KEY_REQUEST_ID, safeId);
    }

    public static void setTraceId(String traceId) {
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(MDC_KEY_TRACE_ID, traceId.trim());
        }
    }

    public static void setSpanId(String spanId) {
        if (spanId != null && !spanId.isBlank()) {
            MDC.put(MDC_KEY_SPAN_ID, spanId.trim());
        }
    }

    public static void setContext(String requestId, String correlationId, String traceId, String spanId) {
        MDC.put(MDC_KEY_REQUEST_ID, sanitizeOrGenerate(requestId));
        MDC.put(MDC_KEY_CORRELATION_ID, sanitizeOrGenerate(correlationId));
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(MDC_KEY_TRACE_ID, traceId.trim());
        }
        if (spanId != null && !spanId.isBlank()) {
            MDC.put(MDC_KEY_SPAN_ID, spanId.trim());
        }
    }

    public static void clear() {
        MDC.remove(MDC_KEY_CORRELATION_ID);
        MDC.remove(MDC_KEY_REQUEST_ID);
        MDC.remove(MDC_KEY_TRACE_ID);
        MDC.remove(MDC_KEY_SPAN_ID);
        MDC.remove(MDC_KEY_USER_EMAIL);
        MDC.remove(MDC_KEY_JOB_ID);
        MDC.remove(MDC_KEY_JOB_TYPE);
    }
}
