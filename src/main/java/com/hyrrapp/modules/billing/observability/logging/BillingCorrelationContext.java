package com.hyrrapp.modules.billing.observability.logging;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * Thread-safe MDC correlation context for billing requests, background jobs, and webhook delivery.
 * Ensures consistent end-to-end tracing across service boundaries and asynchronous executions.
 */
public final class BillingCorrelationContext {

    public static final String MDC_CORRELATION_ID = "correlationId";
    public static final String MDC_TRACE_ID = "traceId";
    public static final String MDC_TENANT_ID = "tenantId";
    public static final String MDC_OPERATION_TYPE = "operationType";
    public static final String MDC_PROVIDER = "provider";

    private BillingCorrelationContext() {}

    /**
     * Opens an AutoCloseable correlation scope. Automatically clears MDC variables upon close.
     */
    public static Scope openScope(String correlationId, String tenantId, String operationType, String provider) {
        String effectiveCorrId = (correlationId != null && !correlationId.isBlank())
                ? correlationId.trim()
                : "bill_corr_" + UUID.randomUUID().toString().replace("-", "");

        String traceId = UUID.randomUUID().toString().replace("-", "");

        MDC.put(MDC_CORRELATION_ID, effectiveCorrId);
        MDC.put(MDC_TRACE_ID, traceId);

        if (tenantId != null && !tenantId.isBlank()) {
            MDC.put(MDC_TENANT_ID, tenantId.trim());
        }
        if (operationType != null && !operationType.isBlank()) {
            MDC.put(MDC_OPERATION_TYPE, operationType.trim());
        }
        if (provider != null && !provider.isBlank()) {
            MDC.put(MDC_PROVIDER, provider.trim().toUpperCase());
        }

        return new Scope();
    }

    public static String getCorrelationId() {
        return MDC.get(MDC_CORRELATION_ID);
    }

    public static String getTraceId() {
        return MDC.get(MDC_TRACE_ID);
    }

    public static String getTenantId() {
        return MDC.get(MDC_TENANT_ID);
    }

    public static class Scope implements AutoCloseable {
        @Override
        public void close() {
            MDC.remove(MDC_CORRELATION_ID);
            MDC.remove(MDC_TRACE_ID);
            MDC.remove(MDC_TENANT_ID);
            MDC.remove(MDC_OPERATION_TYPE);
            MDC.remove(MDC_PROVIDER);
        }
    }
}
