package com.hyrrapp.common.observability.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Enterprise HTTP request observability metrics collector (Module 12).
 * Enforces strict low-cardinality dimensions to prevent metric series explosion.
 */
@Component
@Slf4j
public class HttpRequestObservabilityMetrics {

    public static final String METRIC_HTTP_REQUESTS_TOTAL = "hyrrapp.http.requests.total";
    public static final String METRIC_HTTP_REQUEST_DURATION = "hyrrapp.http.requests.duration";
    public static final String METRIC_HTTP_REQUEST_DURATION_ALL = "hyrrapp.http.requests.duration.all";
    public static final String METRIC_HTTP_ERRORS_TOTAL = "hyrrapp.http.errors.total";

    private final MeterRegistry meterRegistry;

    public HttpRequestObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    /**
     * Records execution of an HTTP request with normalized, low-cardinality dimensions.
     */
    public void recordHttpRequest(String method, String rawUri, int statusCode, Duration duration) {
        try {
            String normalizedUri = UriTemplateNormalizer.normalizeUri(rawUri);
            String statusClass = getStatusClass(statusCode);
            String outcome = getOutcome(statusCode);
            String safeMethod = method != null ? method.toUpperCase() : "UNKNOWN";

            // 1. Record Request Count
            Counter.builder(METRIC_HTTP_REQUESTS_TOTAL)
                    .description("Total count of processed HTTP requests")
                    .tag("method", safeMethod)
                    .tag("uri", normalizedUri)
                    .tag("status_class", statusClass)
                    .tag("outcome", outcome)
                    .register(meterRegistry)
                    .increment();

            // 2. Record Request Latency Timer
            Timer.builder(METRIC_HTTP_REQUEST_DURATION)
                    .description("Duration and latency distribution of processed HTTP requests")
                    .tag("method", safeMethod)
                    .tag("uri", normalizedUri)
                    .tag("status_class", statusClass)
                    .tag("outcome", outcome)
                    .register(meterRegistry)
                    .record(duration);

            Timer.builder(METRIC_HTTP_REQUEST_DURATION_ALL)
                    .description("Combined HTTP request latency on this instance")
                    .publishPercentiles(0.95)
                    .register(meterRegistry)
                    .record(duration);

            // 3. Record Error Count if 4xx or 5xx
            if (statusCode >= 400) {
                Counter.builder(METRIC_HTTP_ERRORS_TOTAL)
                        .description("Total count of HTTP request errors")
                        .tag("method", safeMethod)
                        .tag("uri", normalizedUri)
                        .tag("status_class", statusClass)
                        .tag("outcome", outcome)
                        .register(meterRegistry)
                        .increment();
            }
        } catch (Exception ex) {
            // Fail-open: Never allow metrics failures to interrupt business processing
            log.debug("Failed to record HTTP observability metrics: {}", ex.getMessage());
        }
    }

    public static String getStatusClass(int statusCode) {
        if (statusCode >= 200 && statusCode < 300) return "2xx";
        if (statusCode >= 300 && statusCode < 400) return "3xx";
        if (statusCode >= 400 && statusCode < 500) return "4xx";
        if (statusCode >= 500 && statusCode < 600) return "5xx";
        return "other";
    }

    public static String getOutcome(int statusCode) {
        if (statusCode >= 200 && statusCode < 400) return "SUCCESS";
        if (statusCode >= 400 && statusCode < 500) return "CLIENT_ERROR";
        if (statusCode >= 500) return "SERVER_ERROR";
        return "UNKNOWN";
    }
}
