# HirrApp Module 34 — Centralized Observability Architecture

## 1. Executive Summary

HirrApp Module 34 delivers an enterprise-grade, MNC-standard centralized telemetry and observability framework spanning distributed tracing, structured logging, low-cardinality metrics, health/readiness probing, and proactive alert evaluation. As HirrApp migrates from a modular monolith toward independently deployable microservices, observability provides deep, runtime transparency across HTTP client requests, asynchronous thread pools, event bus transactions, outbox publication, and distributed database connections without introducing high cardinality, leaking sensitive credentials, or requiring external proprietary agents.

```mermaid
flowchart TD
    Client["Client / Browser / Super Admin"] -->|HTTP / REST + W3C traceparent| Gateway["API Gateway / Security Filter"]
    Gateway -->|CorrelationFilter / MDC| Services["HirrApp Application Domain Services"]
    Services -->|DefaultTracer| Tracing["Tracing Engine (W3C / OTLP / In-Memory)"]
    Services -->|HttpRequestObservabilityMetrics| Metrics["MeterRegistry / Prometheus Actuator"]
    Services -->|SensitiveDataRedactor| Logs["JSON Structured Logging (Logback)"]
    Services -->|HealthIndicator| Probes["Health & Readiness Probes (/actuator/health)"]
    Metrics -->|Metric Stream| AlertEngine["Alert Evaluation Engine (SLO / SEV-1/2/3)"]
    AlertEngine -->|Firing / Resolved| ActiveAlerts["Active Alerts & Audit History"]
    Services -->|ObservabilityDashboardController| SuperAdminUI["Super Admin Observability Console"]
```

---

## 2. Architectural Pillars

### 2.1 Low-Overhead Distributed Tracing
- **W3C Trace Context Standard**: Implements `traceparent` (version, 32-hex trace ID, 16-hex parent span ID, trace flags) and `tracestate` propagation.
- **Pluggable Span Exporters**: Supports high-throughput in-memory circular ring buffers for local diagnostics and integration testing, as well as standards-compliant OTLP/HTTP JSON exporters for OpenTelemetry collectors (Jaeger, Tempo, Grafana).
- **Probabilistic Sampling**: Externalized sampling ratio (0.0 to 1.0) with guaranteed capture of error spans and critical transaction traces.

### 2.2 Low-Cardinality Metric Normalization
- Strict prevention of series explosion in Prometheus and time-series backends by pre-filtering high-cardinality URI identifiers.
- Route normalization transforms dynamic paths (`/api/v1/jobs/1024/applications/882` -> `/api/v1/jobs/{id}/applications/{id}`).
- Metric tags are strictly limited to `method`, `uri`, `status_class` (2xx, 4xx, 5xx), and `outcome`.

### 2.3 Strict Sensitive Data Redaction
- Zero-leak guarantee for credentials, secrets, and Personally Identifiable Information (PII).
- Automated regex masking replaces passwords, Bearer tokens, JWT signatures, API tokens, OTP verification codes, credit card numbers, and CVVs with `[REDACTED]`.
- Candidate and user email addresses are masked (`j***@company.com`) to satisfy GDPR and CCPA compliance.

### 2.4 Multi-Tier Proactive Alerting
- Real-time rule evaluation across latency, error budget burn rates, HikariCP database pool saturation, and Redis fallback modes.
- Categorized by industry severity (`SEV_1_CRITICAL`, `SEV_2_MAJOR`, `SEV_3_MODERATE`, `SEV_4_LOW`).
- Every alert links directly to executable operational runbooks with step-by-step remediation procedures.

---

## 3. Component Architecture

| Component | Class / Location | Responsibility |
| :--- | :--- | :--- |
| **Correlation Filter** | `com.hyrrapp.config.CorrelationFilter` | Ingress interceptor extracting/generating `X-Request-ID`, `X-Correlation-ID`, and `traceparent`. Sets MDC context and records HTTP metrics. |
| **W3C Trace Context** | `com.hyrrapp.common.observability.correlation.W3CTraceContext` | Parses, validates, and serializes W3C traceparent headers across HTTP and message boundaries. |
| **Default Tracer** | `com.hyrrapp.common.observability.tracing.DefaultTracer` | Manages active span lifecycle, attributes, events, and sampling decisions. |
| **In-Memory Span Exporter** | `com.hyrrapp.common.observability.tracing.InMemorySpanExporter` | Bounded concurrent ring buffer preserving recent spans for admin inspection and testing. |
| **Sensitive Data Redactor** | `com.hyrrapp.common.observability.logging.SensitiveDataRedactor` | Multi-pattern regex sanitizer preventing credential and payment leakage. |
| **HTTP Metrics Collector** | `com.hyrrapp.common.observability.metrics.HttpRequestObservabilityMetrics` | Enforces low-cardinality HTTP request counting, latency timer recording, and error tracking. |
| **Alert Evaluation Engine** | `com.hyrrapp.common.observability.alert.AlertEvaluationEngine` | Evaluates metrics against thresholds, tracks active alerts, and records resolution history. |
| **Observability Dashboard** | `com.hyrrapp.common.observability.controller.ObservabilityDashboardController` | Super Admin REST API exposing health summaries, metrics, trace explorer, and diagnostic tools. |
| **Frontend Console** | `frontend/app/superadmin/observability/` | Interactive administrative interface with live traces, metrics grid, alert management, and redaction sandbox. |

