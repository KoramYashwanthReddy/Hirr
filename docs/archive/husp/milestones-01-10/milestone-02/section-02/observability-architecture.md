# Hirr Unified Search Platform (HUSP) — Module 02: Observability Architecture

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_OBSERVABILITY_ARCHITECTURE.md`

---

## 2. Observability Strategy & Principles

HUSP establishes a comprehensive telemetry framework across the three pillars of observability: Metrics, Logs, and Distributed Tracing.

```
+----------------------------------------------------------------------------------------------------+
|                                    HUSP TELEMETRY PILLARS                                          |
+----------------------------------------------------------------------------------------------------+
|  1. DISTRIBUTED TRACING  | W3C traceparent headers propagate across Gateway, Search, and Kafka.   |
|  2. STRUCTURED LOGGING   | JSON formatted logs with MDC correlation, redacting all candidate PII.  |
|  3. METRICS & ALERTS     | Micrometer timers and Prometheus gauges measuring query latency & lag.  |
+----------------------------------------------------------------------------------------------------+
```

---

## 3. Distributed Tracing & W3C Context Propagation

* **Trace Context Format**: Standard W3C Trace Context specification (`traceparent: 00-<trace_id>-<span_id>-<flags>`).
* **Trace Propagation Flow**:
  1. `hyrrapp-gateway` generates or extracts inbound `traceparent` and `X-Correlation-ID`.
  2. Gateway attaches headers to HTTP requests forwarded to `hyrrapp-search-service`.
  3. `CorrelationFilter` binds the IDs to SLF4J MDC (`Mapped Diagnostic Context`).
  4. Outbox events and Kafka messages embed the trace context in the event envelope (`traceContext` field).
  5. Search event consumers extract the trace context and continue the span during OpenSearch document indexing.

---

## 4. Structured Logging & PII Redaction Policy

To prevent sensitive personal candidate information and authentication credentials from leaking into log aggregators (Elasticsearch / CloudWatch / Datadog), logging is governed by strict redaction rules:

### 4.1 Permitted Search Log Attributes
* `timestamp`: ISO-8601 UTC string.
* `level`: `INFO`, `WARN`, `ERROR`, `DEBUG`.
* `correlationId` & `traceId`: Unique request identifiers.
* `tenantId`: Integer company identifier.
* `userId`: Authenticated user ID (opaque identifier).
* `domain`: Search category (`JOBS`, `COMPANIES`, `CANDIDATES`).
* `tookMs`: Search execution duration.
* `totalHits`: Matched document count.
* `cacheHit`: Boolean (`true` / `false`).

### 4.2 STRICTLY REDACTED LOG ATTRIBUTES
* **Authorization Headers**: Bearer tokens, JWT strings, and API keys are completely stripped by `SafeHttpLoggingFilter`.
* **Candidate PII**: Phone numbers, email addresses, and residential streets are scrubbed via Logback pattern masking.
* **Plaintext Query Scrubbing**: If query strings match recognized regex patterns for email addresses or phone numbers, they are replaced with `[REDACTED_QUERY]`.

---

## 5. Metrics Catalog & Prometheus Gauges

HUSP exposes metrics via Spring Boot Actuator at `/actuator/prometheus`:

| Metric Name | Type | Description | Target SLO Baseline |
|---|---|---|---|
| `search.query.duration.seconds` | Timer | Latency distribution of search query execution | p95 <= 60ms, p99 <= 150ms |
| `search.query.total` | Counter | Total search requests partitioned by domain and status | Concurrency: up to 500 RPS |
| `search.query.errors` | Counter | Search query failures partitioned by error code | Error rate < 0.1% |
| `search.engine.circuit_breaker.state` | Gauge | State of Resilience4j circuit breaker (0=Closed, 1=Open) | 0 (Closed) |
| `search.cache.hit.ratio` | Gauge | Ratio of cache hits to total eligible search queries | Target >= 60% |
| `search.ingestion.lag.seconds` | Gauge | Time delay between DB event generation and index visibility | SLA <= 2.0s |
| `search.kafka.consumer.lag` | Gauge | Unconsumed message backlog on search Kafka topics | Backlog < 500 messages |
| `search.dlq.events.total` | Counter | Poison-pill events diverted to dead-letter queue | 0 in normal operation |

---

## 6. Health & Readiness Probes

Exposed at `/actuator/health` and integrated into Kubernetes container lifecycle:

1. **Liveness Probe (`/actuator/health/liveness`)**:
   - Verifies JVM responsiveness and internal thread pool health.
   - Failure triggers container restart.
2. **Readiness Probe (`/actuator/health/readiness`)**:
   - Verifies connectivity to OpenSearch cluster (HTTP ping to `/_cluster/health`), Redis, and PostgreSQL.
   - If OpenSearch is temporarily unavailable but `LocalProjectionSearchEngine` is active, readiness status reports `UP` with degraded annotation:
     ```json
     {
       "status": "UP",
       "components": {
         "openSearch": {"status": "DOWN", "details": "Cluster unreachable, local fallback active"},
         "localProjectionDb": {"status": "UP"},
         "redis": {"status": "UP"}
       }
     }
     ```

