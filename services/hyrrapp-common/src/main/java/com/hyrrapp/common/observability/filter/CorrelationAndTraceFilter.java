package com.hyrrapp.common.observability.filter;

import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.config.CorrelationContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

/**
 * Enterprise HTTP request correlation and distributed trace filter for microservices (Module 05).
 * Establishes request ID, correlation ID, W3C traceparent, MDC context, and structured logging.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class CorrelationAndTraceFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        long startNanos = System.nanoTime();

        // 1. Resolve Request ID
        String incomingRequestId = request.getHeader(CorrelationContext.HEADER_REQUEST_ID);
        String safeRequestId = CorrelationContext.sanitizeOrGenerate(incomingRequestId);

        // 2. Resolve Correlation ID
        String incomingCorrelationId = request.getHeader(CorrelationContext.HEADER_CORRELATION_ID);
        String safeCorrelationId = (incomingCorrelationId != null && !incomingCorrelationId.isBlank())
                ? CorrelationContext.sanitizeOrGenerate(incomingCorrelationId)
                : safeRequestId;

        // 3. Resolve W3C Trace Context
        String incomingTraceparent = request.getHeader(W3CTraceContext.HEADER_TRACEPARENT);
        W3CTraceContext traceContext = W3CTraceContext.parseOrGenerate(incomingTraceparent);

        // 4. Populate MDC Context
        CorrelationContext.setContext(safeRequestId, safeCorrelationId, traceContext.getTraceId(), traceContext.getSpanId());
        MDC.put("clientIp", getClientIp(request));

        // 5. Attach Response Headers
        response.setHeader(CorrelationContext.HEADER_REQUEST_ID, safeRequestId);
        response.setHeader(CorrelationContext.HEADER_CORRELATION_ID, safeCorrelationId);
        response.setHeader(W3CTraceContext.HEADER_TRACEPARENT, traceContext.toTraceparentHeader());

        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationNanos = System.nanoTime() - startNanos;
            Duration duration = Duration.ofNanos(durationNanos);

            if (log.isInfoEnabled()) {
                String safeUri = SensitiveDataRedactor.redact(request.getRequestURI());
                log.info("HTTP {} {} -> {} in {}ms [correlationId={}, traceId={}]",
                        request.getMethod(), safeUri, response.getStatus(), duration.toMillis(),
                        safeCorrelationId, traceContext.getTraceId());
            }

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
