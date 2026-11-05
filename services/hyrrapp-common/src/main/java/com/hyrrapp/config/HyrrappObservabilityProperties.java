package com.hyrrapp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Enterprise observability configuration properties (Module 34).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.observability")
public class HyrrappObservabilityProperties {

    /**
     * Master switch for shared observability foundation.
     */
    private boolean enabled = true;

    /**
     * Whether HTTP request tracking and correlation header handling is enabled.
     */
    private boolean requestTrackingEnabled = true;

    /**
     * Whether Micrometer HTTP request metrics are collected.
     */
    private boolean metricsEnabled = true;

    /**
     * Whether W3C Trace Context (traceparent) parsing and propagation is enabled.
     */
    private boolean w3cTracingEnabled = true;

    /**
     * Whether sensitive data redaction is active in structured logs.
     */
    private boolean redactionEnabled = true;

    /**
     * Primary HTTP header name for request correlation.
     */
    private String headerRequestId = "X-Request-ID";

    /**
     * Secondary HTTP header name for cross-service workflow correlation.
     */
    private String headerCorrelationId = "X-Correlation-ID";

    /**
     * W3C standard traceparent header name.
     */
    private String headerTraceparent = "traceparent";
}

