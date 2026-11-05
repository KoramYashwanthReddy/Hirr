# HirrApp Module 34 — Distributed Tracing Configuration and OpenTelemetry Integration

## 1. Overview

HirrApp features an asynchronous, OpenTelemetry-compatible distributed tracing implementation managed through `DefaultTracer`, `TracingProperties`, and pluggable `SpanExporter` strategies. Tracing operates in-memory for local integration testing and can dispatch spans to remote OTLP collectors (Jaeger, Grafana Tempo, SigNoz) via HTTP/JSON.

---

## 2. Configuration Properties Reference

Tracing behavior is configured via `application.yaml` under the `hyrrapp.tracing` prefix:

```yaml
hyrrapp:
  tracing:
    enabled: ${HYRRAPP_TRACING_ENABLED:true}
    service-name: ${HYRRAPP_TRACING_SERVICE_NAME:hyrrapp-monolith}
    environment: ${HYRRAPP_TRACING_ENVIRONMENT:development}
    sample-rate: ${HYRRAPP_TRACING_SAMPLE_RATE:1.0}
    otlp-endpoint: ${HYRRAPP_TRACING_OTLP_ENDPOINT:http://localhost:4318/v1/traces}
    exporter-type: ${HYRRAPP_TRACING_EXPORTER_TYPE:in-memory}
    in-memory-capacity: ${HYRRAPP_TRACING_IN_MEMORY_CAPACITY:5000}
    sanitize-attributes: ${HYRRAPP_TRACING_SANITIZE_ATTRIBUTES:true}
```

### Property Dictionary

| Property | Default | Description |
| :--- | :--- | :--- |
| `enabled` | `true` | Master switch for tracing instrumentation. When false, spans operate as no-ops. |
| `service-name` | `hyrrapp-monolith`| Canonical OpenTelemetry service name (e.g. `hyrrapp-gateway`, `hyrrapp-billing`). |
| `environment` | `development` | Environment tag attached to all exported spans (`development`, `staging`, `production`). |
| `sample-rate` | `1.0` | Probabilistic sampling ratio between `0.0` (0%) and `1.0` (100%). |
| `otlp-endpoint`| `http://localhost:4318/v1/traces` | HTTP endpoint URL for OpenTelemetry Collector OTLP/HTTP traces receiver. |
| `exporter-type`| `in-memory` | Exporter strategy: `in-memory` (ring buffer), `otlp` (HTTP POST), or `none`. |
| `in-memory-capacity` | `5000` | Maximum number of completed spans retained in memory for admin inspection. |
| `sanitize-attributes` | `true` | When true, automatically redacts passwords, tokens, and PII from span tags. |

---

## 3. Span Exporter Architectures

### 3.1 InMemorySpanExporter
- Implemented as a lock-free, concurrent bounded deque (`ConcurrentLinkedDeque<TraceSpan>`).
- Safely evicts oldest spans when `maxCapacity` is reached.
- Provides immediate O(1) in-process queries for automated integration tests and the Super Admin live trace viewer.

### 3.2 OtlpHttpSpanExporter
- Serializes completed spans into the standard OpenTelemetry protobuf/JSON payload format:
```json
{
  "resourceSpans": [{
    "resource": {
      "attributes": [
        {"key": "service.name", "value": {"stringValue": "hyrrapp-monolith"}},
        {"key": "deployment.environment", "value": {"stringValue": "production"}}
      ]
    },
    "scopeSpans": [{
      "spans": [{
        "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
        "spanId": "00f067aa0ba902b7",
        "name": "GET /api/v1/jobs/{id}",
        "kind": 1,
        "startTimeUnixNano": 1730380800000000000,
        "endTimeUnixNano": 1730380800025000000,
        "status": {"code": 1}
      }]
    }]
  }]
}
```
- Dispatches asynchronously over HTTP with connection timeouts and circuit breaking to prevent telemetry delivery from impacting application request throughput.

