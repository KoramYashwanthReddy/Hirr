# MODULE 06 — OBSERVABILITY & DISTRIBUTED TRACING INTEGRATION

## 1. Unified Observability Architecture

Module 06 seamlessly integrates with Module 05's enterprise observability pipeline, ensuring distributed visibility across service boundaries while enforcing strict low-cardinality metric conventions and zero-leak sensitive data redaction.

```mermaid
graph LR
    subgraph Observability Pipeline
        W3C[W3C Traceparent Header] --> MDC[MDC Context]
        MDC --> Logs[Structured JSON Logs]
        MDC --> Async[MdcTaskDecorator]
        Metrics[Micrometer Registry] --> BoundedTags[Bounded Low-Cardinality Tags]
    end
```

---

## 2. Distributed Tracing & W3C `traceparent` Lifecycle

Every internal service request propagates the standard W3C Trace Context recommendation (`traceparent: 00-{traceId}-{spanId}-{flags}`):
1. **Gateway Ingress**: Incoming requests are checked by [`CorrelationAndTraceFilter.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/filter/CorrelationAndTraceFilter.java). If `traceparent` is absent, a cryptographically secure 32-character hex trace ID and 16-character hex span ID are generated.
2. **Context Binding**: The trace context is bound to SLF4J MDC (`traceId`, `spanId`, `correlationId`) and stored in [`CorrelationContext.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/config/CorrelationContext.java).
3. **Outbound Inter-Service Call**: [`InternalServiceRequestInterceptor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceRequestInterceptor.java) generates a new child span ID while preserving the parent `traceId`, attaching the updated `traceparent` header to the outbound HTTP request.
4. **Asynchronous Context Handover**: When work is dispatched to worker thread pools, [`MdcTaskDecorator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/async/MdcTaskDecorator.java) clones the MDC context to the executing worker thread and guarantees thread cleanup upon task completion.

---

## 3. Low-Cardinality Resilience Metrics Catalog

All resilience and discovery metrics are registered via [`InternalCommunicationMetrics.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/metrics/InternalCommunicationMetrics.java) with strict tag bounding:

| Metric Name | Type | Allowed Low-Cardinality Tags | Description |
|---|---|---|---|
| `internal.communication.requests` | Timer | `caller`, `target_service`, `method`, `status` (`SUCCESS`, `ERROR`, `TIMEOUT`, `FALLBACK`) | Latency and execution rate of all internal calls |
| `internal.communication.resolution.failures` | Counter | `target` (canonical service name or `empty`/`invalid`) | Tracks unapproved or malicious anti-SSRF service resolutions |
| `internal.communication.retries` | Counter | `caller`, `target_service` | Total count of transient retry attempts executed |
| `internal.communication.circuit_breaker.tripped` | Counter | `service` | Tracks circuit breaker transitions from `CLOSED` to `OPEN` |
| `internal.communication.bulkhead.rejections` | Counter | `caller`, `target_service` | Rejections caused by downstream concurrency saturation |

### Cardinality Guardrails:
* **NEVER Tagged With**: Dynamic URLs, query parameters, User IDs, Tenant IDs, UUIDs, Request IDs, or Exception messages.
* **Tag Value Normalization**: HTTP methods are strictly normalized (`GET`, `POST`, `PUT`, `DELETE`). Statuses belong to a bounded enum set.

---

## 4. Structured Logging & Error Attribution

Logs distinguish between the initial transient failure, subsequent retry attempts, circuit breaker events, and fallbacks:
* **Retry Attempt Log**:
  `INFO c.h.c.c.r.RetryPolicy: Retry attempt 1/3 for GET on 'billing' after 10ms backoff due to: [billing] 503 SERVICE_UNAVAILABLE [trace: c-123]`
* **Exhaustion Log**:
  `WARN c.h.c.c.r.RetryPolicy: Exhausted all 3 retry attempts for call to 'billing' [GET]`
* **Circuit Breaker Trip**:
  `WARN c.h.c.c.r.CircuitBreaker: Circuit breaker for 'billing' exceeded failure threshold (3/3). Tripping to OPEN.`
* **Fallback Activation**:
  `INFO c.h.c.c.r.ResilientInternalExecutor: CircuitBreaker OPEN for 'billing'. Invoking fallback for call from 'gateway'.`
