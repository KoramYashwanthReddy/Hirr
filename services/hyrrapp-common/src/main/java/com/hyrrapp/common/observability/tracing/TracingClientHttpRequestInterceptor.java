package com.hyrrapp.common.observability.tracing;

import com.hyrrapp.config.CorrelationContext;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

/**
 * Spring ClientHttpRequestInterceptor that instruments outbound HTTP calls,
 * creating CLIENT spans and propagating W3C traceparent and X-Correlation-ID headers.
 */
public class TracingClientHttpRequestInterceptor implements ClientHttpRequestInterceptor {

    private final Tracer tracer;

    public TracingClientHttpRequestInterceptor(Tracer tracer) {
        this.tracer = tracer;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        if (tracer == null) {
            return execution.execute(request, body);
        }

        String spanName = "HTTP " + request.getMethod() + " " + request.getURI().getHost();
        TraceSpan clientSpan = tracer.startSpan(spanName, SpanKind.CLIENT);
        clientSpan.setAttribute("http.method", request.getMethod().name());
        clientSpan.setAttribute("http.url", request.getURI().toString());

        // Inject headers
        String correlationId = CorrelationContext.getCorrelationId();
        if (correlationId.isBlank()) {
            correlationId = TraceContext.getCorrelationId();
        }
        if (correlationId.isBlank()) {
            correlationId = clientSpan.getTraceId();
        }

        String traceparent = String.format("00-%s-%s-01", clientSpan.getTraceId(), clientSpan.getSpanId());
        request.getHeaders().set("traceparent", traceparent);
        request.getHeaders().set(CorrelationContext.HEADER_CORRELATION_ID, correlationId);
        request.getHeaders().set(CorrelationContext.HEADER_REQUEST_ID, correlationId);

        try {
            ClientHttpResponse response = execution.execute(request, body);
            clientSpan.setAttribute("http.status_code", response.getStatusCode().value());
            if (response.getStatusCode().isError()) {
                clientSpan.recordException(new IOException("Downstream HTTP error: " + response.getStatusCode()));
            } else {
                clientSpan.setStatusOk();
            }
            return response;
        } catch (IOException ex) {
            clientSpan.recordException(ex);
            throw ex;
        } finally {
            tracer.endSpan(clientSpan);
        }
    }
}
