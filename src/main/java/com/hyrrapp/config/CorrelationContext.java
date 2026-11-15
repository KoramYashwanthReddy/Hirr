package com.hyrrapp.config;

import org.slf4j.MDC;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;

/**
 * Enterprise correlation and trace context manager for HTTP requests,
 * asynchronous tasks, background jobs, and event processing (Module 29).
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

    private static final Pattern SAFE_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9\\-_]{4,64}$");

    private CorrelationContext() {
        // utility class
    }

    /**
     * Validates and returns a safe correlation ID. Generates a fresh UUID if input is invalid or absent.
     */
    public static String sanitizeOrGenerate(String id) {
        if (id != null) {
            String trimmed = id.trim();
            if (SAFE_ID_PATTERN.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return UUID.randomUUID().toString();
    }

    /**
     * Gets the current correlation ID from MDC.
     */
    public static String getCorrelationId() {
        String cid = MDC.get(MDC_KEY_CORRELATION_ID);
        if (cid != null && !cid.isBlank()) {
            return cid;
        }
        String rid = MDC.get(MDC_KEY_REQUEST_ID);
        return (rid != null && !rid.isBlank()) ? rid : "";
    }

    /**
     * Gets the current request ID from MDC.
     */
    public static String getRequestId() {
        String rid = MDC.get(MDC_KEY_REQUEST_ID);
        return (rid != null && !rid.isBlank()) ? rid : getCorrelationId();
    }

    /**
     * Gets the current trace ID from MDC.
     */
    public static String getTraceId() {
        String tid = MDC.get(MDC_KEY_TRACE_ID);
        return (tid != null && !tid.isBlank()) ? tid : "";
    }

    /**
     * Gets the current span ID from MDC.
     */
    public static String getSpanId() {
        String sid = MDC.get(MDC_KEY_SPAN_ID);
        return (sid != null && !sid.isBlank()) ? sid : "";
    }

    /**
     * Formats current W3C traceparent string if traceId and spanId are present in MDC.
     */
    public static String getTraceparent() {
        String tid = getTraceId();
        String sid = getSpanId();
        if (!tid.isBlank() && !sid.isBlank()) {
            return String.format("00-%s-%s-01", tid, sid);
        }
        return "";
    }

    /**
     * Explicitly sets the correlation context in MDC.
     */
    public static void setCorrelationId(String id) {
        String safeId = sanitizeOrGenerate(id);
        MDC.put(MDC_KEY_CORRELATION_ID, safeId);
        MDC.put(MDC_KEY_REQUEST_ID, safeId);
    }

    /**
     * Sets distinct request ID and correlation ID in MDC.
     */
    public static void setContext(String requestId, String correlationId, String traceId, String spanId) {
        MDC.put(MDC_KEY_REQUEST_ID, sanitizeOrGenerate(requestId));
        MDC.put(MDC_KEY_CORRELATION_ID, sanitizeOrGenerate(correlationId));
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(MDC_KEY_TRACE_ID, traceId);
        }
        if (spanId != null && !spanId.isBlank()) {
            MDC.put(MDC_KEY_SPAN_ID, spanId);
        }
    }

    /**
     * Clears all MDC keys associated with correlation and security context.
     */
    public static void clear() {
        MDC.remove(MDC_KEY_CORRELATION_ID);
        MDC.remove(MDC_KEY_REQUEST_ID);
        MDC.remove(MDC_KEY_TRACE_ID);
        MDC.remove(MDC_KEY_SPAN_ID);
        MDC.remove(MDC_KEY_USER_EMAIL);
        MDC.remove(MDC_KEY_JOB_ID);
        MDC.remove(MDC_KEY_JOB_TYPE);
    }

    /**
     * Executes a runnable within an established correlation context and guarantees cleanup.
     */
    public static void runWithCorrelation(String correlationId, Runnable runnable) {
        String prevCid = MDC.get(MDC_KEY_CORRELATION_ID);
        String prevRid = MDC.get(MDC_KEY_REQUEST_ID);
        try {
            setCorrelationId(correlationId);
            runnable.run();
        } finally {
            if (prevCid != null) {
                MDC.put(MDC_KEY_CORRELATION_ID, prevCid);
            } else {
                MDC.remove(MDC_KEY_CORRELATION_ID);
            }
            if (prevRid != null) {
                MDC.put(MDC_KEY_REQUEST_ID, prevRid);
            } else {
                MDC.remove(MDC_KEY_REQUEST_ID);
            }
        }
    }

    /**
     * Executes a callable within an established correlation context and guarantees cleanup.
     */
    public static <T> T callWithCorrelation(String correlationId, Callable<T> callable) throws Exception {
        String prevCid = MDC.get(MDC_KEY_CORRELATION_ID);
        String prevRid = MDC.get(MDC_KEY_REQUEST_ID);
        try {
            setCorrelationId(correlationId);
            return callable.call();
        } finally {
            if (prevCid != null) {
                MDC.put(MDC_KEY_CORRELATION_ID, prevCid);
            } else {
                MDC.remove(MDC_KEY_CORRELATION_ID);
            }
            if (prevRid != null) {
                MDC.put(MDC_KEY_REQUEST_ID, prevRid);
            } else {
                MDC.remove(MDC_KEY_REQUEST_ID);
            }
        }
    }
}
