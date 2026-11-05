# Module 34: Notification Observability Architecture & Telemetry Specification

## 1. Executive Summary & Design Principles

The **HirrApp Centralized Observability Architecture** establishes an end-to-end telemetry foundation across the Notification & Email Microservices, the API Gateway, and shared internal communication libraries.

The architecture is built upon five foundational pillars:
1. **Low-Cardinality High-Throughput Metrics**: All metric tags are strictly bounded to enums or whitelisted tokens (e.g. `channel`, `priority`, `outcome`, `status_class`). Unbounded dimensions (such as user IDs, notification IDs, recipient emails, trace IDs, correlation IDs, or arbitrary exception messages) are strictly forbidden from metric labels.
2. **Standardized W3C Distributed Tracing**: Trace context adheres strictly to the W3C Trace Context recommendation (`traceparent: 00-{traceId}-{spanId}-{flags}`), with automatic context propagation across HTTP requests, messaging consumers, and asynchronous background tasks.
3. **Structured & Privacy-Preserving Logging**: Consistent profile-aware logging using Logback. In production, logs output structured JSON containing trace IDs, span IDs, correlation IDs, tenant IDs, and error classifications, while `SensitiveDataRedactor` automatically redacts credentials, JWTs, API tokens, and payment data.
4. **Decoupled Liveness vs. Readiness Health**: Health reporting cleanly separates process survival (`/actuator/health/liveness`) from traffic readiness (`/actuator/health/readiness`), preventing catastrophic restart storms when external dependencies experience temporary degradation.
5. **Actionable Alerting & Runbooks**: Defined SLO error budget burn rates, database pool saturation, P95 latency degradation, and delivery error spikes evaluated via `AlertEvaluationEngine` with documented operational remediation runbooks.

---

## 2. Telemetry Architecture & Component Flow

```mermaid
flowchart TD
    subgraph Clients ["Inbound Ingress & Clients"]
        WEB["Frontend / User API"]
        GW["hyrrapp-gateway (Correlation & Route Registry)"]
        MQ["RabbitMQ / Canonical Event Broker"]
    end

    subgraph ObservabilityLayer ["Module 34 Observability Layer"]
        CTF["CorrelationAndTraceFilter (W3C Header Extraction)"]
        MDC["SLF4J MDC Context (traceId, spanId, tenantId)"]
        SDR["SensitiveDataRedactor (Zero Credential Leakage)"]
        TRC["DefaultTracer & InMemorySpanExporter"]
        MET["NotificationObservabilityMetrics & Micrometer"]
        HLT["NotificationDeliveryHealthIndicator & Probes"]
        ALE["AlertEvaluationEngine (SLO & Metric Thresholds)"]
    end

    subgraph ServiceCore ["hyrrapp-notification-service"]
        API["AdminNotificationObservabilityController"]
        CON["NotificationDomainEventConsumer"]
        NOTIF["NotificationServiceImpl"]
        SCHED["NotificationScheduledWorkflowManager"]
    end

    subgraph MonitoringBackends ["Operational & Monitoring Backends"]
        PROM["Prometheus (/actuator/prometheus)"]
        GRAF["Grafana Dashboards"]
        LOGS["Structured Log Aggregator (Elastic/Loki)"]
    end

    WEB -->|HTTP Requests| GW
    GW -->|traceparent / X-Correlation-ID| CTF
    MQ -->|EventEnvelope with traceId| CON
    CTF --> MDC
    CTF --> TRC
    MDC --> SDR
    SDR --> LOGS
    CON --> MDC
    CON --> MET
    NOTIF --> MET
    SCHED --> MET
    TRC --> API
    MET --> PROM
    PROM --> GRAF
    HLT --> API
    ALE --> API
```

---

## 3. Component Boundaries & Ownership

| Component | Responsibility | Owning Package |
|---|---|---|
| `W3CTraceContext` | Standard W3C `traceparent` parsing, generation, validation, and child span derivation. | `com.hyrrapp.common.observability.correlation` |
| `CorrelationAndTraceFilter` | Inbound HTTP filter: extracts request ID, correlation ID, traceparent, populates MDC, and writes response headers. | `com.hyrrapp.common.observability.filter` |
| `SensitiveDataRedactor` | Redacts passwords, Bearer tokens, API keys, OTPs, CVVs, credit cards, and masks recipient emails. | `com.hyrrapp.common.observability.logging` |
| `NotificationObservabilityMetrics` | Collects domain-specific notification counters, timers, and histograms with bounded tag cardinality. | `com.hyrrapp.notification.observability` |
| `DefaultTracer` | Manages active span lifecycle, attributes, span events, probabilistic sampling, and exporter dispatch. | `com.hyrrapp.common.observability.tracing` |
| `NotificationDeliveryHealthIndicator` | Evaluates PostgreSQL database readiness, Redis cache connectivity, and email delivery provider state. | `com.hyrrapp.notification.health` |
| `AlertEvaluationEngine` | Evaluates live metric thresholds against registered SLO rules, tracking FIRING and RESOLVED alert states. | `com.hyrrapp.common.observability.alert` |
| `AdminNotificationObservabilityController` | Exposes authenticated REST endpoints for health summaries, metrics snapshots, traces, and alert overviews. | `com.hyrrapp.notification.controller` |

