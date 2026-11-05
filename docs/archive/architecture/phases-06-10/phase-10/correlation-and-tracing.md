# Module 10 — Distributed Correlation, Context Propagation & Tracing Architecture

## 1. Overview & Objectives

In a distributed recruitment platform composed of multiple interacting services, tracing a user action across ingress gateways, internal microservices, database transactions, and asynchronous Kafka events is critical for debugging, audit trails, and latency analysis.

Module 10 formalizes the **Distributed Correlation & Tracing Architecture**:
- Establishes standardized HTTP correlation headers (`X-Correlation-ID`, `X-Request-ID`, W3C `traceparent`).
- Enforces strict input validation to prevent Log Injection / CRLF attacks.
- Implements thread-safe Mapped Diagnostic Context (MDC) binding with guaranteed cleanup.
- Propagates trace correlation across asynchronous event envelopes and downstream HTTP clients.

---

## 2. Correlation Header Governance

### 2.1 Header Standardization & Priority

HirrApp inspects incoming requests in the following strict order of precedence:
1. `X-Correlation-ID` (HirrApp Primary Correlation Header)
2. `X-Request-ID` (Common Cloud Ingress Header)
3. `traceparent` (W3C Distributed Tracing Standard, format: `00-{trace-id}-{parent-id}-{flags}`)

If no valid correlation header is provided by the client, HirrApp generates a canonical cryptographically secure identifier: `c-{uuid}` (e.g., `c-4a3b8c9d-1234-5678-90ab-cdef12345678`).

### 2.2 Security: Log Injection & CRLF Defense

Untrusted clients frequently attempt to inject newline characters (`\r`, `\n`) or shell exploits into correlation headers to forge log entries, break SIEM parsers, or execute HTTP Response Splitting.

HirrApp enforces strict regex sanitization via `CorrelationContext.SAFE_ID_PATTERN`:
```java
public static final Pattern SAFE_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9\\-_]{8,64}$");
```

**Sanitization Behavior**:
- If an incoming header contains `\r`, `\n`, semicolons, spaces, or falls outside the 8–64 character length boundary, the input is discarded.
- A warning is logged, and a new, clean correlation identifier is generated.
- The outbound HTTP response always includes the sanitized `X-Correlation-ID` header so clients can cross-reference error reports with server logs.

---

## 3. MDC Thread Lifecycle & Memory Leak Prevention

In standard servlet and reactive architectures, worker threads are pooled. If an MDC context is not meticulously cleared upon request completion, subsequent requests serviced by that thread will inherit the previous tenant's trace context—causing severe log corruption and data cross-contamination.

### 3.1 Guaranteed Lifecycle Pattern

HirrApp executes MDC binding via `CorrelationContextFilter`:

```java
public class CorrelationContextFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String rawHeader = httpRequest.getHeader("X-Correlation-ID");
        if (rawHeader == null || rawHeader.isBlank()) {
            rawHeader = httpRequest.getHeader("X-Request-ID");
        }

        String correlationId = CorrelationContext.sanitizeOrGenerate(rawHeader);

        try {
            CorrelationContext.setCorrelationId(correlationId);
            httpResponse.setHeader("X-Correlation-ID", correlationId);
            chain.doFilter(request, response);
        } finally {
            // Guaranteed cleanup prevents thread-local leakage in worker pool
            CorrelationContext.clear();
        }
    }
}
```

---

## 4. Cross-Service & Cross-Broker Propagation

```mermaid
sequenceDiagram
    autonumber
    actor Client as Web Browser / Client App
    participant GW as hyrrapp-gateway
    participant ServiceA as hyrrapp-application-service
    participant EventBus as Apache Kafka / EventBus
    participant ServiceB as hyrrapp-notification-service

    Client->>GW: POST /api/applications (X-Correlation-ID: c-abc-123)
    Note over GW: Validate header against ^[a-zA-Z0-9\\-_]{8,64}$<br/>Bind c-abc-123 to Gateway MDC
    GW->>ServiceA: HTTP POST (X-Correlation-ID: c-abc-123, traceparent: 00-...)
    Note over ServiceA: Bind c-abc-123 to ServiceA MDC<br/>Log: "[trace: c-abc-123] Application submitted"
    ServiceA->>EventBus: Publish EventEnvelope(correlationId="c-abc-123", causationId="msg-1")
    Note over EventBus: Kafka Record Header:<br/>X-Correlation-ID = c-abc-123
    EventBus->>ServiceB: Deliver EventEnvelope
    Note over ServiceB: Extract envelope.correlationId<br/>Bind c-abc-123 to Worker MDC<br/>Log: "[trace: c-abc-123] Dispatching applicant email"
    ServiceA-->>GW: HTTP 201 Created (X-Correlation-ID: c-abc-123)
    GW-->>Client: HTTP 201 Created (X-Correlation-ID: c-abc-123)
```

### 4.1 Event Envelope Alignment
As established in Module 09, every asynchronous event published to `EnterpriseEventBus` or Kafka carries the correlation context in its standard envelope metadata:
```json
{
  "eventId": "e5c6b6a2-...",
  "eventType": "APPLICATION_SUBMITTED",
  "occurredAt": "2026-10-30T22:24:58.376Z",
  "producer": "hyrrapp-application-service",
  "tenantId": "101",
  "correlationId": "c-abc-123",
  "causationId": "req-987-xyz",
  "payload": { ... }
}
```

Consumers unpack `envelope.getCorrelationId()` and initialize their local `CorrelationContext` before executing domain event listeners, ensuring that log aggregators (e.g. OpenTelemetry, Elasticsearch, CloudWatch) index the entire asynchronous processing chain under a single queryable trace identifier.

