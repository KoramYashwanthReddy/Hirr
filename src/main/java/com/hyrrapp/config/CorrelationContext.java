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
    public static final String MDC_KEY_USER_EMAIL = "userEmail";
    public static final String MDC_KEY_JOB_ID = "jobId";
    public static final String MDC_KEY_JOB_TYPE = "jobType";

    public static final String HEADER_REQUEST_ID = "X-Request-ID";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-ID";

    private static final Pattern SAFE_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9\\-_]{8,64}$");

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
     * Explicitly sets the correlation context in MDC.
     */
    public static void setCorrelationId(String id) {
        String safeId = sanitizeOrGenerate(id);
        MDC.put(MDC_KEY_CORRELATION_ID, safeId);
        MDC.put(MDC_KEY_REQUEST_ID, safeId);
    }

    /**
     * Clears all MDC keys associated with correlation and security context.
     */
    public static void clear() {
        MDC.remove(MDC_KEY_CORRELATION_ID);
        MDC.remove(MDC_KEY_REQUEST_ID);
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
