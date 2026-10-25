# Runtime Logging & Request Correlation Standard

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 08 of 50 — Service Runtime Template & Health Contracts  
**Standard Status:** MANDATORY OBSERVABILITY BASELINE  

---

## 1. Overview and Rationale

In a distributed microservices architecture, a single user transaction traverses multiple independent services (Edge Gateway -> Identity/Core -> Billing -> Notification). Without unified correlation identifiers and structured logging, diagnosing customer-reported issues, latency spikes, or failed transactions across separate container logs is virtually impossible.

This standard establishes the request correlation headers, Mapped Diagnostic Context (MDC) keys, and logging conventions that all HirrApp services must follow.

---

## 2. Standard Distributed Tracing & Correlation Headers

```mermaid
graph LR
    Client -->|X-Request-ID, X-Correlation-ID| Gateway[Edge Gateway]
    Gateway -->|Forward traceparent, X-Correlation-ID| ServiceA[Billing Service]
    ServiceA -->|Forward traceparent, X-Correlation-ID| ServiceB[Notification Service]
```

| Header Name | Standard | Purpose & Behavior | Format / Example |
| :--- | :--- | :--- | :--- |
| `X-Request-ID` | HTTP Header | Unique identifier for a single HTTP request hop | `UUID` / `550e8400-e29b-41d4-a716-446655440000` |
| `X-Correlation-ID` | HTTP Header | End-to-end distributed business flow identifier across services | `UUID` / `corr-flow-999-alpha` |
| `traceparent` | W3C Trace Context | Distributed trace context conforming to W3C specification | `00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01` |
| `X-Internal-Service-Key` | Internal Security | Symmetric authentication token for service-to-service calls | High-entropy token (min 32 bytes) |
| `X-Caller-Service` | Internal Routing | Identifier of the calling upstream microservice | `hyrrapp-gateway`, `hyrrapp-billing` |
| `X-Tenant-ID` | Multitenancy | Authoritative company/tenant boundary for cross-tenant isolation | Numeric ID / `1001` |

---

## 3. Mapped Diagnostic Context (MDC) Standards

All HTTP filters populate the SLF4J MDC before request dispatch and clear it immediately in a `finally` block:

```java
MDC.put("requestId", safeRequestId);
MDC.put("correlationId", safeCorrelationId);
MDC.put("traceId", traceContext.getTraceId());
MDC.put("spanId", traceContext.getSpanId());
MDC.put("clientIp", clientIp);
```

### 3.1 Mandatory Context Cleanup
To prevent memory leaks and thread pollution in pooled web server threads (Tomcat worker threads), `CorrelationContext.clear()` and `MDC.clear()` must execute unconditionally in the filter's `finally` block. Verified by `ServiceRuntimeAndHealthContractsTest$RequestCorrelationTests.testMdcContextCleanup()`.

---

## 4. Structured Log Format Standard

Loggers must emit structured, readable entries with correlation identifiers:

```text
2026-10-24T18:14:23.232+05:30  INFO 20880 --- [hyrrapp-billing-service] [           main] c.h.billing.service.BillingService : HTTP POST /internal/billing/checkout -> 200 in 18ms [correlationId=corr-flow-999, traceId=4bf92f3577b34da6a3ce929d0e0e4736]
```

### 4.1 Log Sanitization & Sensitive Data Redaction
* Passwords, bearer tokens, credit card PANs, and JWT secrets must NEVER appear in log files.
* Request URIs containing sensitive tokens are passed through `SensitiveDataRedactor.redact()`.
* Log forging / CRLF injection: `CorrelationContext.sanitizeOrGenerate()` strips `\r` and `\n` to prevent attackers from injecting fake log lines.

---

## 5. Integration Points for Future Modules

* **Module 23 (Distributed Tracing & OpenTelemetry):** The `W3CTraceContext` and `CorrelationAndTraceFilter` implemented in `hyrrapp-common` provide the drop-in integration points for OpenTelemetry B3/W3C propagators and Jaeger/Zipkin collectors.
* **Module 24 (Prometheus Metrics & Micrometer):** Service identification and request durations captured in `CorrelationAndTraceFilter` provide labels for Prometheus histograms.
