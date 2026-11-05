# Notification & Email Microservices — Correlation, Causation & Trace Context Management

## 1. Overview
In a distributed microservice architecture, end-to-end observability requires unbroken request tracing across the API Gateway, business microservices, event brokers, background workers, and asynchronous notification dispatchers.

This document formalizes the **Correlation, Causation, and W3C Trace Context Lifecycle** implemented across `hyrrapp-notification-service`, `hyrrapp-gateway`, and `hyrrapp-common`.

---

## 2. Distributed Tracing Headers

| Header Name | Standard / Specification | Origin / Source | Propagation Policy | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **`traceparent`** | W3C Trace Context Level 1 | Edge Gateway or Client | Injected / Propagated across all HTTP and Event hops | 4-part W3C header: `00-{traceId}-{spanId}-{traceFlags}` for OpenTelemetry / distributed tracing. |
| **`tracestate`** | W3C Trace Context Level 1 | Gateway / APM agents | Propagated verbatim if present | Vendor-specific routing or sampling metadata. |
| **`X-Correlation-Id`** | HirrApp Distributed Standard | Edge Gateway or Client | Propagated across all HTTP and AMQP envelopes | Business transaction correlation ID across all related asynchronous spans. |
| **`X-Causation-Id`** | Event-Driven Architecture Pattern | Upstream Event Producer | Set to the event ID or message ID that directly caused this step | Trace cause-and-effect chains (e.g. `JobApplicationCreated` event -> `InterviewReminderNotification`). |
| **`X-Request-Id`** | HTTP Gateway Standard | Client or Edge Gateway | Propagated to direct downstream hop | Unique ID per individual HTTP wire transaction. |

---

## 3. Sanitization & Log-Injection Prevention

Incoming header values cannot be trusted implicitly. Malicious clients may supply carriage return/line feed characters (`\r\n`) to execute **Log Injection / CRLF Injection** attacks, or supply massive strings (> 1MB) to cause denial of service.

The `CorrelationContext.sanitizeOrGenerate(String rawId)` method enforces strict validation:
1. **Null or Blank Check**: If null, empty, or whitespace-only, generates a fresh random `UUIDv4`.
2. **Length Bounding**: Maximum permissible length is **64 characters**. Any identifier exceeding 64 characters is rejected and replaced with a fresh `UUIDv4`.
3. **Character Whitelist**: The identifier must match the regex pattern:
   ```regex
   ^[a-zA-Z0-9_\-\.:]{1,64}$
   ```
4. **CRLF & Control Characters**: Any carriage return (`\r`), newline (`\n`), null byte, or non-printable character triggers immediate discard and replacement with `UUID.randomUUID().toString()`.

---

## 4. MDC Binding & Asynchronous Context Cleanup

### 4.1 MDC Key Standards
```java
public static final String MDC_KEY_CORRELATION_ID = "correlationId";
public static final String MDC_KEY_TRACE_ID = "traceId";
public static final String MDC_KEY_SPAN_ID = "spanId";
public static final String MDC_KEY_TENANT_ID = "tenantId";
```

### 4.2 Lifecycle Invariant: Guaranteed Cleanup
In shared thread pools (Tomcat worker threads, Netty event loops, or Spring `@Async` executor pools), failing to clear MDC context causes **thread context leakage**, where subsequent unrelated requests inherit stale tenant or correlation IDs.

Enforcement via `try-finally` in filters and interceptors:
```java
try {
    String correlationId = CorrelationContext.sanitizeOrGenerate(request.getHeader(CORRELATION_ID_HEADER));
    CorrelationContext.setCorrelationId(correlationId);
    MDC.put(MDC_KEY_CORRELATION_ID, correlationId);
    
    filterChain.doFilter(request, response);
} finally {
    CorrelationContext.clear();
    MDC.remove(MDC_KEY_CORRELATION_ID);
    MDC.remove(MDC_KEY_TENANT_ID);
    MDC.clear();
}
```

---

## 5. Event Context Preservation
When publishing events via `EventEnvelope`, the producing service captures:
- `correlationId` from active `CorrelationContext`
- `eventId` as fresh UUID
- `causationId` from current message or request ID
- `sourceService` (e.g. `hyrrapp-notification-service`)
- `tenantId` from authenticated security context

When consuming the event in another service or thread:
- The consumer extracts these fields from the `EventEnvelope` and binds them to its local MDC before executing business logic, preserving the unbroken audit trail across messaging boundaries.

