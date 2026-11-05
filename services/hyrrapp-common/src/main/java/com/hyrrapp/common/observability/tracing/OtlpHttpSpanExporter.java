package com.hyrrapp.common.observability.tracing;

import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collection;

/**
 * OpenTelemetry OTLP/HTTP JSON span exporter with fail-safe error isolation.
 * Guarantees that remote collector outages or timeouts never disrupt business requests.
 */
@Slf4j
public class OtlpHttpSpanExporter implements SpanExporter {

    private final String endpoint;
    private final HttpClient httpClient;
    private final Duration timeout;

    public OtlpHttpSpanExporter(String endpoint) {
        this(endpoint, Duration.ofSeconds(3));
    }

    public OtlpHttpSpanExporter(String endpoint, Duration timeout) {
        this.endpoint = endpoint;
        this.timeout = timeout;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
    }

    @Override
    public void export(Collection<TraceSpan> spans) {
        if (spans == null || spans.isEmpty() || endpoint == null || endpoint.isBlank()) {
            return;
        }

        try {
            // Simplified OTLP JSON structure for HTTP transport
            StringBuilder json = new StringBuilder("{\"resourceSpans\":[{\"scopeSpans\":[{\"spans\":[");
            boolean first = true;
            for (TraceSpan s : spans) {
                if (!first) json.append(",");
                json.append(String.format(
                        "{\"traceId\":\"%s\",\"spanId\":\"%s\",\"parentSpanId\":\"%s\",\"name\":\"%s\",\"kind\":\"%s\"}",
                        s.getTraceId(), s.getSpanId(),
                        s.getParentSpanId() != null ? s.getParentSpanId() : "",
                        s.getName(), s.getKind()
                ));
                first = false;
            }
            json.append("]}]}]}");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                    .build();

            // Send asynchronously to avoid blocking
            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .whenComplete((res, ex) -> {
                        if (ex != null) {
                            log.debug("[OTLP-EXPORTER] Export failed safely: {}", ex.getMessage());
                        }
                    });
        } catch (Exception ex) {
            log.debug("[OTLP-EXPORTER] Export invocation failed safely: {}", ex.getMessage());
        }
    }
}
