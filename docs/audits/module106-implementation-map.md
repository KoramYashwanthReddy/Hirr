# Module 106: Distributed Tracing, Correlation IDs & Centralized Structured Logging
## Phase 22 — Reliability, Observability & Performance
### Implementation Map & Architectural Invariant Verification

---

### 1. Executive Context & Modular Architecture

HirrApp functions as a high-performance **modular monolith with background workers** (asynchronous thread pools, scheduled executors, outbox publishers, and event listeners). In this architecture, distributed tracing and correlation must:
1. Provide unbroken request-to-log diagnostic visibility across incoming HTTP filters, application services, database operations, background tasks, and outbound integrations.
2. Avoid pretending in-memory Java method invocations are network service boundaries.
3. Propagate standards-compliant **W3C Trace Context** (`traceparent`) and correlation headers (`X-Request-ID`, `X-Correlation-ID`) across genuine boundaries.
4. Guarantee zero ThreadLocal / MDC leakage across shared worker thread pools.
5. Scrub all sensitive credentials, JWTs, secrets, and payment data from telemetry streams.

---

### 2. Core Invariants & Technical Controls

| Invariant ID | Name | Architectural Control | Enforcement Mechanism |
|---|---|---|---|
| **INV-OBS-01** | Safe Correlation ID | Validates `^[a-zA-Z0-9\-_]{4,64}$`, rejects control chars (`\r`, `\n`) | `CorrelationFilter`, `CorrelationContext.sanitizeOrGenerate` |
| **INV-OBS-02** | W3C Trace Context | `00-{traceId}-{spanId}-{flags}` (32 hex / 16 hex) | `W3CTraceContext`, `DefaultTracer`, `HttpTracePropagator` |
| **INV-OBS-03** | Context Cleanup | Cleans up MDC and `TraceContext` in `finally` blocks | `CorrelationFilter`, `TraceContextDecorator` |
| **INV-OBS-04** | Async Propagation | Snapshots parent MDC & active span to async worker | `TraceContextDecorator`, `MdcTaskDecorator` |
| **INV-OBS-05** | Independent Job Context | Generates fresh root context for scheduled jobs | `ObservabilityInvestigationService.executeWithJobContext` |
| **INV-OBS-06** | Zero Sensitive Leakage | Redacts credentials, tokens, cards, and database internals | `SensitiveDataRedactor`, `SensitiveDataMaskingConverter` |
| **INV-OBS-07** | Low Cardinality | Uses normalized route templates (`/api/v1/jobs/{id}`) | `UriTemplateNormalizer`, `CorrelationFilter` |
| **INV-OBS-08** | Fail-Safe Telemetry | Tracing/exporter errors never disrupt business logic | `DefaultTracer.endSpan`, `InMemorySpanExporter` |

---

### 3. Execution Boundaries & Telemetry Propagation Flow

```mermaid
sequenceDiagram
    autonumber
    actor Client as HTTP Client / Browser
    participant Filter as CorrelationFilter (Highest Precedence)
    participant Sec as JwtAuthenticationFilter & Security
    participant App as Application Service & Controller
    participant Async as Async Executor (TraceContextDecorator)
    participant Outbound as InternalRestClientFactory / Interceptor
    participant Ext as External Partner / Integration

    Client->>Filter: HTTP Request [X-Correlation-ID / traceparent]
    Note over Filter: Validate Correlation ID (INV-OBS-01)<br/>Extract or generate W3C traceparent (INV-OBS-02)<br/>Start SERVER TraceSpan & populate MDC
    Filter->>Sec: Passes request with active MDC
    Note over Sec: Populates userEmail & tenantId in MDC
    Sec->>App: Invokes Controller Method
    App->>Async: Dispatches background task
    Note over Async: TraceContextDecorator restores MDC & active span (INV-OBS-04)
    App->>Outbound: Outbound HTTP Call
    Note over Outbound: Injects traceparent, X-Request-ID, X-Correlation-ID
    Outbound->>Ext: External HTTP Request
    Ext-->>Outbound: Downstream Response
    App-->>Filter: Response Complete
    Note over Filter: Injects X-Request-ID, X-Correlation-ID, traceparent to Response<br/>Records metrics & structured log<br/>finally: MDC.clear(), TraceContext.clear() (INV-OBS-03)
    Filter-->>Client: HTTP Response [200 OK + Telemetry Headers]
```

---

### 4. Structured Logging Schema

#### Production (`prod`, `staging` profiles):
Machine-parseable single-line JSON with redaction and CRLF escaping:
```json
{
  "timestamp": "2026-11-15T13:10:00.000Z",
  "level": "INFO",
  "service": "hyrrapp-backend",
  "thread": "http-nio-8080-exec-1",
  "logger": "com.hyrrapp.modules.support.incident.controller",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "spanId": "00f067aa0ba902b7",
  "correlationId": "corr-7f89b1c2-9a3d-4c5e",
  "tenantId": "1001",
  "clientIp": "192.168.1.100",
  "message": "Resolved security incident SEC-INC-2026-001 for company 1001",
  "exception": ""
}
```

#### Development & Testing (`dev`, `default`, `test` profiles):
Human-readable colored console with correlation tags:
```text
2026-11-15 13:10:00.000 INFO  [main] [traceId=4bf92f3577b34da6a3ce929d0e0e4736] [corrId=corr-7f89b1c2-9a3d-4c5e] com.hyrrapp.config.CorrelationFilter - HTTP GET /api/v1/jobs -> 200 in 15ms [correlationId=corr-7f89b1c2-9a3d-4c5e, traceId=4bf92f3577b34da6a3ce929d0e0e4736]
```

---

### 5. Threat Model & Residual Risk Assessment

1. **Log Forgery / CWE-117**:
   - Threat: Malicious user inputs carriage return (`\r`) or line feed (`\n`) characters to forge fake log entries or split logs.
   - Mitigation: `SensitiveDataRedactor` and Logback `%replace` replace `[\r\n\t\"]` with spaces; `CorrelationContext.sanitizeOrGenerate` strictly rejects IDs containing CRLF characters.
2. **Credential & Secret Leakage**:
   - Threat: API keys, JWT bearer tokens, database passwords, credit cards, or OTP codes leak into logs or telemetry traces.
   - Mitigation: `SensitiveDataMaskingConverter` composite converter intercepting all log statements, stripping credentials before writing to appenders.
3. **MDC Thread Context Poisoning**:
   - Threat: When servlet container threads or async thread pools are reused, a subsequent request inherits the previous tenant's identity or correlation ID.
   - Mitigation: Strict `finally { MDC.clear(); TraceContext.clear(); }` enforcement across `CorrelationFilter`, `TenantContextFilter`, `TraceContextDecorator`, and async job executors.
4. **Denial of Service via High Cardinality**:
   - Threat: Embedding user IDs, search query strings, or timestamps into span names causing telemetry storage explosion.
   - Mitigation: Strict enforcement of low-cardinality route templates (`UriTemplateNormalizer`) and fixed operation names.

