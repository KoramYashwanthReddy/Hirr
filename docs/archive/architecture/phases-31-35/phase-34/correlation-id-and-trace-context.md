# HirrApp Module 34 — Correlation ID and W3C Trace Context Specification

## 1. Overview

HirrApp unifies request tracking and distributed trace propagation using standard W3C Trace Context (`traceparent` and `tracestate`) complemented by backward-compatible `X-Request-ID` and `X-Correlation-ID` HTTP headers.

---

## 2. Header Conventions and Context Flow

```mermaid
sequenceDiagram
    autonumber
    actor Client as Browser / External Client
    participant GW as Gateway / CorrelationFilter
    participant App as Application Service
    participant Msg as Kafka / Outbox
    participant Ext as Downstream Service / Partner

    Client->>GW: HTTP Request (Optional: X-Request-ID, traceparent)
    GW->>GW: Parse or Mint W3C Trace Context (traceId, spanId)
    GW->>GW: Populate SLF4J MDC (requestId, correlationId, traceId)
    GW->>App: Forward Request with traceparent & X-Correlation-ID
    App->>App: Execute Service Logic (Record TraceSpan)
    App->>Msg: Publish Event with traceparent in RecordHeaders
    App->>Ext: Outbound HTTP with HttpTracePropagator
    GW-->>Client: HTTP Response (X-Request-ID, X-Correlation-ID, traceparent)
```

---

## 3. W3C Trace Context Formal Syntax

The `traceparent` header follows the 4-part W3C recommendation:
```
version - trace_id                         - parent_id        - trace_flags
00      - 4bf92f3577b34da6a3ce929d0e0e4736 - 00f067aa0ba902b7 - 01
```

- **version** (2 hex digits): `00` denotes current W3C specification.
- **trace_id** (32 hex digits): Unique identifier for the distributed transaction; cannot be all zeros (`00000000000000000000000000000000`).
- **parent_id** (16 hex digits): Caller span identifier; cannot be all zeros (`0000000000000000`).
- **trace_flags** (2 hex digits): Bit field indicating sampling. `01` = recorded/sampled; `00` = not sampled.

### Child Span Generation Rule
When an upstream call generates downstream spans, the `trace_id` is preserved identically while a new random 16-hex digit `span_id` is minted:
```java
String childSpanId = generateHex(16);
String childTraceparent = String.format("00-%s-%s-%s", traceId, childSpanId, traceFlags);
```

---

## 4. Correlation Identifiers

| Header Key | Format / Pattern | Scope & Lifecycle | MDC Key |
| :--- | :--- | :--- | :--- |
| `traceparent` | `00-{32hex}-{16hex}-{2hex}` | End-to-end distributed transaction across all services and brokers. | `traceId`, `spanId` |
| `X-Request-ID` | `REQ-{8hex}` or Client UUID | Ephemeral identifier per individual HTTP request hop. | `requestId` |
| `X-Correlation-ID`| `CORR-{8hex}` or Client UUID | Persistent business correlation ID across multi-step transactions. | `correlationId` |

---

## 5. Thread Context & Asynchronous Propagation

Because Java Web servers and Spring Boot utilize worker thread pools, context propagation must traverse thread boundaries.
1. **Thread Hand-off**: `MdcTaskDecorator` captures the calling thread's MDC context map.
2. **Execution**: Decorates the `Runnable` submitted to `TaskExecutor`.
3. **Restoration**: Sets the captured MDC context in the worker thread before execution.
4. **Cleanup**: Clears the MDC in a `finally` block to prevent dirty thread leaks in reused threads.

