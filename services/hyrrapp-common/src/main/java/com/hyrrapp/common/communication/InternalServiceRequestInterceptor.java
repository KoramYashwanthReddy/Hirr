package com.hyrrapp.common.communication;

import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import com.hyrrapp.config.CorrelationContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.time.Duration;

/**
 * Client HTTP interceptor that automatically attaches correlation headers,
 * W3C traceparent, tenant context, caller service identity, time-bound HMAC signatures,
 * and records low-cardinality internal communication metrics (Module 05).
 */
@Slf4j
public class InternalServiceRequestInterceptor implements ClientHttpRequestInterceptor {

    private final String callerServiceName;
    private final String internalServiceKey;
    private final InternalCommunicationMetrics metrics;

    public InternalServiceRequestInterceptor(String callerServiceName, String internalServiceKey) {
        this(callerServiceName, internalServiceKey, null);
    }

    public InternalServiceRequestInterceptor(String callerServiceName, String internalServiceKey, InternalCommunicationMetrics metrics) {
        this.callerServiceName = callerServiceName;
        this.internalServiceKey = internalServiceKey;
        this.metrics = metrics;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {

        // 1. Correlation & Tracing Propagation
        String correlationId = CorrelationContext.getCorrelationId();
        if (StringUtils.hasText(correlationId)) {
            request.getHeaders().set(CorrelationContext.HEADER_REQUEST_ID, correlationId);
            request.getHeaders().set(CorrelationContext.HEADER_CORRELATION_ID, correlationId);
        }

        String traceparent = CorrelationContext.getTraceparent();
        if (StringUtils.hasText(traceparent)) {
            request.getHeaders().set(CorrelationContext.HEADER_TRACEPARENT, traceparent);
        } else {
            W3CTraceContext freshContext = W3CTraceContext.parseOrGenerate(null);
            request.getHeaders().set(CorrelationContext.HEADER_TRACEPARENT, freshContext.toTraceparentHeader());
        }

        // 2. Caller Service Identity
        String caller = StringUtils.hasText(callerServiceName) ? callerServiceName : "unknown-service";
        request.getHeaders().set(InternalTenantContext.HEADER_CALLER_SERVICE, caller);

        // 3. Cryptographic Time-Bound HMAC Request Signing with Replay Nonce
        if (StringUtils.hasText(internalServiceKey)) {
            long timestampMs = System.currentTimeMillis();
            String nonce = java.util.UUID.randomUUID().toString();
            String path = request.getURI().getRawPath();
            if (request.getURI().getRawQuery() != null) {
                path = path + "?" + request.getURI().getRawQuery();
            }
            String signature = InternalHmacSigner.sign(caller, timestampMs, request.getMethod().name(), path, nonce, internalServiceKey);

            request.getHeaders().set(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(timestampMs));
            request.getHeaders().set(InternalHmacSigner.HEADER_NONCE, nonce);
            request.getHeaders().set(InternalHmacSigner.HEADER_SIGNATURE, signature);

            // Backward compatibility header
            request.getHeaders().set(InternalTenantContext.HEADER_INTERNAL_KEY, internalServiceKey);
        }

        // 4. Tenant Context Propagation
        String tenantId = InternalTenantContext.getTenantId();
        if (StringUtils.hasText(tenantId)) {
            request.getHeaders().set(InternalTenantContext.HEADER_TENANT_ID, tenantId);
        }

        long startNanos = System.nanoTime();
        try {
            ClientHttpResponse response = execution.execute(request, body);
            if (metrics != null) {
                Duration duration = Duration.ofNanos(System.nanoTime() - startNanos);
                String target = extractTarget(request);
                metrics.recordRequest(caller, target, response.getStatusCode().value(), duration);
            }
            return response;
        } catch (SocketTimeoutException ex) {
            if (metrics != null) {
                metrics.recordTimeout(caller, extractTarget(request));
            }
            throw ex;
        } catch (IOException ex) {
            if (metrics != null) {
                metrics.recordFailure(caller, extractTarget(request), "IO_EXCEPTION");
            }
            throw ex;
        }
    }

    private String extractTarget(HttpRequest request) {
        if (request.getURI() != null && request.getURI().getHost() != null) {
            return request.getURI().getHost();
        }
        return "internal-target";
    }
}
