# HirrApp Module 43: Tracing & Request Correlation Architecture

## 1. Architecture Overview: Modular Monolith Reality

HirrApp is structured as an enterprise modular monolith with distinct domain modules (Recruitment, Jobs, Billing, Calendar, SuperAdmin). 

Rather than simulating fictitious inter-service network RPC boundaries across localhost, HirrApp implements **high-performance, in-process distributed trace propagation and request correlation** adhering to W3C Trace Context recommendations.

---

## 2. Inbound & Outbound Trace Propagation

### 2.1 HTTP Boundary (`CorrelationFilter` & `HttpTracePropagator`)
* **Inbound Inspection:**
  * Inspects `traceparent` (W3C standard format: `version-traceId-parentId-traceFlags`).
  * If absent, automatically generates a cryptographic 128-bit W3C trace ID and 64-bit span ID.
  * Inspects `X-Correlation-ID` and `X-Request-ID`. If provided, sanitizes the incoming token against injection; otherwise generates a UUIDv4.
* **Outbound Injection:**
  * Injects `traceparent`, `X-Correlation-ID`, and `X-Request-ID` into every HTTP response.
  * Injects W3C headers into outbound `RestClient` / `RestTemplate` calls via `TracingClientHttpRequestInterceptor`.

### 2.2 Asynchronous & Thread-Pool Boundary (`MdcTaskDecorator`)
* When asynchronous tasks are dispatched via `@Async` or `ThreadPoolTaskExecutor`, `MdcTaskDecorator` captures the calling thread's MDC context (`traceId`, `correlationId`, `tenantId`) and restores it on the executing worker thread.
* Context is guaranteed to be purged in a `finally` block to prevent thread pool memory leaks or context contamination between pooled threads.

### 2.3 Event & Message Broker Boundary (`EventEnvelope` & `TransactionalOutboxService`)
* Every domain event stored in `outbox_events` and published via `EnterpriseEventBus` encapsulates an `EventEnvelope` containing:
  * `eventId`: Unique event UUID.
  * `correlationId`: Originating business request correlation ID.
  * `traceId`: W3C trace identifier.
  * `tenantId`: Tenant context.
* When consumers (such as `RecruitmentConsumerCoordinator` or `NotificationService`) claim and process an event, the consumer inbox extracts the envelope's correlation context and restores it in MDC before executing business handlers.

---

## 3. Log Injection Protection

Untrusted incoming HTTP headers (`X-Correlation-ID` or `X-Request-ID`) could potentially be used for log injection (CWE-117) if malicious users inject CRLF characters (`\r\n`).
- **Mitigation:** `CorrelationContext.sanitizeOrGenerate` validates that the correlation token consists solely of alphanumeric characters and hyphens (`[a-zA-Z0-9_-]{1,64}`).
- If any prohibited characters or line breaks are detected, the untrusted input is discarded and a safe UUID is generated.

---

## 4. Current Limitations & Future APM Integration

- In local and test profiles, traces are maintained in-memory via `InMemorySpanExporter` and output in structured logs.
- For production enterprise deployments, `OtlpHttpSpanExporter` can be enabled to export traces directly to an OpenTelemetry collector, Jaeger, or Datadog agent without code changes.

