package com.hyrrapp.common.observability.tracing;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Externalized configuration properties for HirrApp Distributed Tracing (Module 23).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.tracing")
public class TracingProperties {

    /** Master switch for distributed tracing instrumentation */
    private boolean enabled = true;

    /** Canonical service name (e.g. hyrrapp-monolith, hyrrapp-gateway, hyrrapp-billing-service) */
    private String serviceName = "hyrrapp-monolith";

    /** Deployment environment (development, staging, production) */
    private String environment = "development";

    /** Probabilistic sampling ratio between 0.0 (none) and 1.0 (all) */
    private double sampleRate = 1.0;

    /** OpenTelemetry Collector OTLP/HTTP traces endpoint */
    private String otlpEndpoint = "http://localhost:4318/v1/traces";

    /** Exporter mechanism: "in-memory", "otlp", "logging", or "none" */
    private String exporterType = "in-memory";

    /** Maximum in-memory spans retained for local diagnostics */
    private int inMemoryCapacity = 5000;

    /** Strips sensitive attributes (passwords, tokens, credentials) from span tags */
    private boolean sanitizeAttributes = true;
}
