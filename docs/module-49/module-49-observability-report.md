# MODULE 49 — OBSERVABILITY REPORT

## 1. Metrics and Tracing Architecture

HirrApp standardizes observability across all runtime components via Micrometer and OpenTelemetry compatible abstractions:
- **Micrometer Metrics**:
  - `http.server.requests`: Latency timer with percentiles (P50, P90, P95, P99) and status tags.
  - `jvm.memory.used`, `jvm.gc.pause`: Heap, metaspace, and garbage collection duration tracking.
  - `hyrrapp.circuitbreaker.state`: Numeric gauges exposing circuit breaker state (0 = CLOSED, 1 = HALF_OPEN, 2 = OPEN).
  - `hyrrapp.bulkhead.available`: Concurrency semaphore gauge measuring remaining capacity.
  - `hyrrapp.cache.hit` / `hyrrapp.cache.miss`: Cache-aside metrics distinguishing hot Redis data from fallback queries.

- **Distributed Tracing & W3C Trace Context**:
  - `HttpTracePropagator` parses and formats standard W3C `traceparent` headers (`00-{traceId}-{spanId}-{flags}`).
  - Validates format: 32 hex character trace ID and 16 hex character parent span ID.
  - Generates conformant compliant spans when incoming headers are absent or malformed.

---

## 2. Context Propagation & MDC Correlation

- **Filter Pipeline**: `CorrelationFilter` acts at the edge of Spring Security / web request filters:
  - Header inspection: Reads `X-Correlation-ID`, `X-Request-ID`, and `traceparent`.
  - Sanitization: Validates UUID / alphanumeric characters; strips control characters, newlines, and malicious log injection vectors.
  - Default Alignment: If `X-Request-ID` is missing, `CorrelationFilter` aligns `safeRequestId = safeCorrelationId`, ensuring single-request trace matching across log aggregators.
  - Response Injection: Mirrors `X-Correlation-ID` and `X-Request-ID` back into HTTP response headers.
  - Context Clean-up: MDC variables (`correlationId`, `requestId`, `traceId`, `spanId`, `tenantId`) are guaranteed cleared in a `finally` block to prevent thread-pool leakage.

---

## 3. Structured Logging & Sensitive Data Masking

- **Sensitive Data Protection**:
  - Implemented via `SensitiveDataRedactor` and log masking converters.
  - Automatically identifies and redacts:
    - Passwords, client secrets, and API keys (`[REDACTED]`).
    - Bearer JWT tokens (`Bearer eyJ...` masked to `Bearer [REDACTED_TOKEN]`).
    - Credit cards / payment details.
    - Personal PII (e.g., candidate email addresses partially masked).
  - High-cardinality values (raw query params with credentials, unindexed UUID dumps) are excluded from log messages.

---

## 4. Health and Readiness Probe Behavior

- **Liveness Probe** (`/actuator/health/liveness`):
  - Handled by `HyrrAppLivenessProbeIndicator`.
  - Indicates purely whether the JVM process is alive and internal execution threads are responsive.
  - **Critical Rule**: Liveness **never** fails due to temporary external dependency outages (PostgreSQL timeout, Redis unavailability, or ATS webhook lag). Failing liveness causes Kubernetes/container orchestrators to restart healthy containers, leading to cascading crash loops.
- **Readiness Probe** (`/actuator/health/readiness`):
  - Handled by `HyrrAppObservabilityHealthIndicator`.
  - Evaluates whether the application can safely accept traffic.
  - Reports `STATUS: UP` under normal conditions.
  - Reports `STATUS: DEGRADED` (or `OUT_OF_SERVICE`) if mandatory core state is corrupted or unrecoverable, while permitting graceful read-only fallback when Redis cache is down.

---

## 5. Dashboard & Alerting Readiness

- **Super Admin Observability API**:
  - Path: `GET /api/v1/super-admin/observability/overview`
  - Returns:
    - Application status and uptime.
    - Active circuit breakers with failure rates, trip counts, and states.
    - Redis & cache cluster availability and fallback counters.
    - SLO Error Budget metrics (e.g., 99.9% target budget with remaining error tolerance).
- **Circuit Breaker Admin Reset**:
  - Path: `POST /api/v1/super-admin/observability/circuit-breakers/{name}/reset`
  - Allows Super Admins to manually reset an open circuit breaker back to `CLOSED` after external dependency recovery.
