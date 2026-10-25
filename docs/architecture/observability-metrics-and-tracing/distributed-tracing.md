# PHASE C — DISTRIBUTED TRACING & TRACE CONTEXT PROPAGATION

## 1. Tracing Standard & Specification

HirrApp implements distributed tracing context propagation conforming to the **W3C Trace Context Specification** (Recommendation 2021).

The canonical header is:
```http
traceparent: {version}-{trace_id}-{parent_id/span_id}-{trace_flags}
```

* **`version`**: 2 hexadecimal digits (always `00`).
* **`trace_id`**: 32 hexadecimal digits (16 bytes). Represents the entire distributed transaction lifecycle. Must not be all zeros (`00000000000000000000000000000000`).
* **`parent_id` / `span_id`**: 16 hexadecimal digits (8 bytes). Represents the calling hop's span identifier. Must not be all zeros (`0000000000000000`).
* **`trace_flags`**: 2 hexadecimal digits (typically `01` for sampled, `00` for recorded but unsampled).

Example:
```http
traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01
```

---

## 2. End-to-End Tracing Flow

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant GW as hyrapp-gateway
    participant SEC as Security / Filter
    participant NOTIF as hyrapp-notification
    participant DB as Postgres (Isolated DB)

    Client->>GW: GET /api/v1/notifications (Optional traceparent)
    Note over GW: Parse or Generate W3CTraceContext<br/>traceId=d773f97f... spanId=a514e7...
    GW->>SEC: Forward downstream with traceparent: 00-d773f97f...-a514e7...-01
    Note over SEC: InternalServiceSecurityFilter extracts traceparent<br/>Sets CorrelationContext & MDC traceId
    SEC->>NOTIF: Handle business logic
    NOTIF->>DB: Query authoritative DB (HikariCP)
    NOTIF-->>SEC: 200 OK + Payload
    SEC-->>GW: Return response + traceparent header
    GW-->>Client: 200 OK (Echo traceparent & X-Correlation-ID)
```

---

## 3. Propagation Across Boundaries

### 1. Inbound Edge Gateway (`hyrrapp-gateway`)
* Inbound external requests are inspected for `traceparent`.
* If absent or invalid, a fresh 32-hex trace ID and 16-hex span ID are generated.
* When forwarding downstream in `GatewayForwardingService.java`:
  ```java
  W3CTraceContext traceContext = W3CTraceContext.parseOrGenerate(request.getHeader("traceparent"));
  headers.set(W3CTraceContext.HEADER_TRACEPARENT, traceContext.toTraceparentHeader());
  headers.set(CorrelationContext.HEADER_CORRELATION_ID, correlationId);
  ```

### 2. Internal Service Security Filter (`InternalServiceSecurityFilter`)
* Intercepts `/internal/**` requests across all microservices and monolith.
* Parses incoming `traceparent` using `W3CTraceContext.parseOrGenerate(traceparentHeader)`.
* Puts `traceId` and `spanId` into `MDC` and `CorrelationContext`.
* Echoes `traceparent` back in the HTTP response headers for caller tracing continuity.

### 3. Outbound Internal HTTP REST Client (`InternalServiceRequestInterceptor`)
* Intercepts all outgoing calls initiated via `InternalRestClientFactory` or `RestTemplate`.
* Extracts existing trace context from `CorrelationContext` or generates a child span via:
  ```java
  W3CTraceContext currentContext = W3CTraceContext.parseOrGenerate(
      CorrelationContext.getTraceId().orElse(null)
  );
  W3CTraceContext childSpan = currentContext.createChildSpan();
  request.getHeaders().set(W3CTraceContext.HEADER_TRACEPARENT, childSpan.toTraceparentHeader());
  ```
* Ensures parent-child span linkage is maintained without creating duplicate trace IDs.

### 4. Asynchronous Domain Event Publication (`EventEnvelope<T>`)
* Domain events published via the transactional outbox or event buses carry tracing attributes directly in the envelope:
  ```json
  {
    "eventId": "evt_998877665544",
    "eventType": "candidate.profile.updated",
    "eventVersion": 1,
    "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
    "correlationId": "corr-uuid-1234",
    "payload": { ... }
  }
  ```
* Downstream subscribers extract `traceId` and restore it into their local MDC upon event receipt.

---

## 4. Production OpenTelemetry Collector Integration Architecture

While the codebase implements the standard W3C context and Micrometer Observation instrumentation locally, full distributed span visualization requires an external OpenTelemetry Collector or tracing backend (Jaeger, Zipkin, or Grafana Tempo).

### Recommended Production Deployment Topology

```mermaid
graph LR
    GW[hyrrapp-gateway] -->|OTLP gRPC 4317| OTEL[OpenTelemetry Collector]
    NOTIF[hyrrapp-notification] -->|OTLP gRPC 4317| OTEL
    BILL[hyrrapp-billing] -->|OTLP gRPC 4317| OTEL
    MONO[hyrrapp monolith] -->|OTLP gRPC 4317| OTEL
    OTEL -->|Storage| TEMPO[Grafana Tempo / Jaeger]
    TEMPO -->|Visualize| GRAF[Grafana Dashboard]
```

### Environment Configuration Properties

To enable OTLP span export in production without changing application code:

```properties
# OpenTelemetry Auto-Configuration (Environment-Driven)
management.tracing.sampling.probability=0.1
management.otlp.tracing.endpoint=http://otel-collector.observability.svc:4318/v1/traces
management.otlp.tracing.timeout=3s
```

In development and local test environments, span export remains safely disabled or routed to standard logging/MDC without requiring external collector containers.
