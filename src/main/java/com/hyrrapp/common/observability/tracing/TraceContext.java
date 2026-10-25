package com.hyrrapp.common.observability.tracing;

import java.util.Optional;

/**
 * Thread-local context manager holding active TraceSpan and correlation pointers.
 * Guarantees zero leakage across thread boundaries when paired with decorators or filters.
 */
public final class TraceContext {

    private static final ThreadLocal<TraceSpan> CURRENT_SPAN = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_CORRELATION_ID = new ThreadLocal<>();

    private TraceContext() {}

    public static Optional<TraceSpan> currentSpan() {
        return Optional.ofNullable(CURRENT_SPAN.get());
    }

    public static void setCurrentSpan(TraceSpan span) {
        if (span != null) {
            CURRENT_SPAN.set(span);
        } else {
            CURRENT_SPAN.remove();
        }
    }

    public static String getTraceId() {
        TraceSpan span = CURRENT_SPAN.get();
        return span != null ? span.getTraceId() : "";
    }

    public static String getSpanId() {
        TraceSpan span = CURRENT_SPAN.get();
        return span != null ? span.getSpanId() : "";
    }

    public static String getCorrelationId() {
        String cid = CURRENT_CORRELATION_ID.get();
        return cid != null ? cid : "";
    }

    public static void setCorrelationId(String correlationId) {
        if (correlationId != null && !correlationId.isBlank()) {
            CURRENT_CORRELATION_ID.set(correlationId);
        } else {
            CURRENT_CORRELATION_ID.remove();
        }
    }

    public static void clear() {
        CURRENT_SPAN.remove();
        CURRENT_CORRELATION_ID.remove();
    }
}
