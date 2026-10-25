package com.hyrrapp.config;

import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.metrics.HttpRequestObservabilityMetrics;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

/**
 * Enterprise HTTP request correlation and distributed trace filter (Module 12).
 * Establishes request ID, correlation ID, W3C traceparent, MDC context, and low-cardinality metrics.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class CorrelationFilter extends OncePerRequestFilter {

    public static final String CORRELATION_HEADER = CorrelationContext.HEADER_REQUEST_ID;
    public static final String ALT_CORRELATION_HEADER = CorrelationContext.HEADER_CORRELATION_ID;

    @Autowired(required = false)
    private HttpRequestObservabilityMetrics httpRequestObservabilityMetrics;

    @Autowired(required = false)
    private com.hyrrapp.common.observability.tracing.Tracer tracer;

    public CorrelationFilter() {
    }

    public CorrelationFilter(HttpRequestObservabilityMetrics httpRequestObservabilityMetrics) {
        this.httpRequestObservabilityMetrics = httpRequestObservabilityMetrics;
    }

    public CorrelationFilter(HttpRequestObservabilityMetrics httpRequestObservabilityMetrics,
                             com.hyrrapp.common.observability.tracing.Tracer tracer) {
        this.httpRequestObservabilityMetrics = httpRequestObservabilityMetrics;
        this.tracer = tracer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        long startNanos = System.nanoTime();

        // 1. Resolve Safe Request ID & Correlation ID via HttpTracePropagator
        String safeCorrelationId = com.hyrrapp.common.observability.tracing.HttpTracePropagator.extractCorrelationId(request);
        String incomingRequestId = request.getHeader(CORRELATION_HEADER);
        String safeRequestId = (incomingRequestId != null && !incomingRequestId.isBlank())
                ? CorrelationContext.sanitizeOrGenerate(incomingRequestId)
                : safeCorrelationId;

        // 2. Resolve W3C / B3 Trace Context
        W3CTraceContext traceContext = com.hyrrapp.common.observability.tracing.HttpTracePropagator.extract(request);

        // 3. Start Server Span if Tracer is configured
        com.hyrrapp.common.observability.tracing.TraceSpan serverSpan = null;
        if (tracer != null) {
            String routeName = "HTTP " + request.getMethod() + " " + request.getRequestURI();
            serverSpan = tracer.startSpan(routeName, com.hyrrapp.common.observability.tracing.SpanKind.SERVER,
                    traceContext.getTraceId(), traceContext.getParentSpanId());
            serverSpan.setAttribute("http.method", request.getMethod());
            serverSpan.setAttribute("http.route", request.getRequestURI());
            serverSpan.setAttribute("http.client_ip", getClientIp(request));
        }

        // 4. Populate MDC Context & TraceContext
        MDC.put(CorrelationContext.MDC_KEY_REQUEST_ID, safeRequestId);
        MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, safeCorrelationId);
        MDC.put(CorrelationContext.MDC_KEY_TRACE_ID, traceContext.getTraceId());
        MDC.put(CorrelationContext.MDC_KEY_SPAN_ID, traceContext.getSpanId());
        MDC.put("clientIp", getClientIp(request));
        com.hyrrapp.common.observability.tracing.TraceContext.setCorrelationId(safeCorrelationId);

        // 5. Attach Response Headers
        response.setHeader(CORRELATION_HEADER, safeRequestId);
        response.setHeader(ALT_CORRELATION_HEADER, safeCorrelationId);
        response.setHeader(W3CTraceContext.HEADER_TRACEPARENT, traceContext.toTraceparentHeader());

        try {
            filterChain.doFilter(request, response);
            if (serverSpan != null) {
                serverSpan.setAttribute("http.status_code", response.getStatus());
                if (response.getStatus() >= 400) {
                    serverSpan.recordException(new IOException("HTTP " + response.getStatus()));
                } else {
                    serverSpan.setStatusOk();
                }
            }
        } catch (Exception ex) {
            if (serverSpan != null) {
                serverSpan.setAttribute("http.status_code", 500);
                serverSpan.recordException(ex);
            }
            throw ex;
        } finally {
            if (serverSpan != null && tracer != null) {
                tracer.endSpan(serverSpan);
            }

            long durationNanos = System.nanoTime() - startNanos;
            Duration duration = Duration.ofNanos(durationNanos);

            // 6. Record Request Observability Metrics and Structured Logging
            if (httpRequestObservabilityMetrics != null) {
                httpRequestObservabilityMetrics.recordHttpRequest(
                        request.getMethod(),
                        request.getRequestURI(),
                        response.getStatus(),
                        duration
                );
            }

            if (log.isInfoEnabled()) {
                String safeUri = com.hyrrapp.common.observability.logging.SensitiveDataRedactor.redact(request.getRequestURI());
                log.info("HTTP {} {} -> {} in {}ms [correlationId={}, traceId={}]",
                        request.getMethod(), safeUri, response.getStatus(), duration.toMillis(),
                        safeCorrelationId, traceContext.getTraceId());
            }

            // 7. Guaranteed Context Cleanup
            com.hyrrapp.common.observability.tracing.TraceContext.clear();
            CorrelationContext.clear();
            MDC.remove("clientIp");
            MDC.clear();
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
