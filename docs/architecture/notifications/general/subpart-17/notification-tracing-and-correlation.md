# Module 34: Notification Distributed Tracing & W3C Correlation Specification

## 1. W3C Traceparent Standard & Wire Format

HirrApp implements the standard W3C Trace Context recommendation across all microservices:
```
traceparent: {version}-{trace_id}-{parent_id/span_id}-{trace_flags}
```
Example: `00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01`

### Header Definitions & Roles

| Header Name | Standard | Purpose & Constraints |
|---|---|---|
| `traceparent` | W3C Recommendation | Carries 32-hex `traceId`, 16-hex parent `spanId`, and 2-hex `traceFlags` (`01` = sampled). |
| `X-Request-ID` | IETF Informal | Edge ingress request identifier, assigned by `hyrrapp-gateway` or load balancer. |
| `X-Correlation-ID` | Enterprise Convention | Multi-hop business workflow correlation token (e.g. `req-recruitment-88214`). |

---

## 2. Distributed Propagation Channels

### A. HTTP Synchronous Inter-Service Calls
1. **Inbound HTTP**:
   `CorrelationAndTraceFilter` extracts `traceparent`, `X-Request-ID`, and `X-Correlation-ID`.
   - If present and valid, extracts `traceId` and parent `spanId`.
   - If absent or malformed, generates a fresh 32-hex `traceId` and 16-hex `spanId`.
   - Populates SLF4J MDC with `traceId`, `spanId`, `correlationId`, and `clientIp`.
   - Attaches `traceparent` and correlation headers to the HTTP response.
2. **Outbound HTTP**:
   `TracingClientHttpRequestInterceptor` automatically injects the active W3C `traceparent` header into outbound `RestClient` / `RestTemplate` calls to downstream microservices (e.g. Identity, Billing, Profile).

### B. Asynchronous Message Broker (RabbitMQ / Domain Events)
1. **Event Publication**:
   `EventEnvelope<?>` embeds `traceId`, `correlationId`, and `eventId`.
2. **Event Consumption**:
   `NotificationDomainEventConsumer` extracts `traceId` from the envelope and registers child trace spans before handing off to the notification pipeline, ensuring unbroken traceability from event producer to email delivery.

### C. Background Jobs & Asynchronous Tasks
`MdcTaskDecorator` captures the MDC context from parent threads (e.g., scheduled workflow triggering threads) and propagates it to worker executor threads, cleaning up MDC in a `finally` block to prevent thread pool context bleeding.

---

## 3. Span Lifecycle, Sampling & Storage

```mermaid
sequenceDiagram
    participant Gateway as API Gateway
    participant Filter as CorrelationAndTraceFilter
    participant Service as NotificationService
    participant Tracer as DefaultTracer
    participant Exporter as InMemorySpanExporter

    Gateway->>Filter: HTTP POST /api/v1/notifications (traceparent)
    Filter->>Tracer: startSpan("CREATE /api/v1/notifications", SERVER)
    Tracer-->>Filter: TraceSpan (traceId, spanId)
    Filter->>Service: createNotification(...)
    Service->>Tracer: addEvent("notification_accepted")
    Service-->>Filter: NotificationResponse
    Filter->>Tracer: endSpan(TraceSpan, status=OK)
    Tracer->>Exporter: export(List<TraceSpan>)
    Exporter-->>Tracer: stored (circular buffer 5000)
    Filter-->>Gateway: HTTP 201 Created (traceparent in response)
```

- **Probabilistic Sampler**: Configured via `hyrrapp.tracing.sample-rate` (default: 1.0 in dev/test, 0.1 in high-volume production).
- **In-Memory Diagnostic Exporter**: Maintains a circular bounded buffer (5000 spans) queryable via `/api/admin/observability/traces` without requiring an external Jaeger or Tempo instance.
- **OTLP/HTTP Exporter Support**: Can stream batches to OpenTelemetry Collector endpoint (`http://localhost:4318/v1/traces`) by setting `hyrrapp.tracing.exporter-type: otlp`.

