# Distributed Tracing Architecture (Module 23)

### 1. Conceptual Architecture
```
[Client / Browser]
       |
       v (HTTP with X-Correlation-ID & traceparent)
+-------------------------------------------------------------------+
| API Gateway (hyrrapp-gateway)                                      |
| - CorrelationFilter: Extracts/generates W3C Trace Context          |
| - Starts SERVER Span ("HTTP POST /api/v1/jobs")                   |
| - Injects traceparent & X-Correlation-ID to Downstream Calls       |
+-------------------------------------------------------------------+
       |
       v (Internal REST Call with W3CTraceContext)
+-------------------------------------------------------------------+
| Job Service (hyrrapp-job-service / Monolith)                       |
| - Extracts traceparent, continues distributed trace               |
| - Executes local DB transaction (Job + OutboxEvent)               |
| - Stores correlationId & causationId atomically in outbox_events   |
+-------------------------------------------------------------------+
       |
       v (Outbox Relay Sweep)
+-------------------------------------------------------------------+
| Outbox Relay Publisher (ReliableOutboxEventPublisher)             |
| - Starts PRODUCER Span ("kafka.publish.job")                      |
| - Injects traceparent & X-Correlation-ID into Kafka Message Headers|
+-------------------------------------------------------------------+
       |
       v (Kafka Topic: hyrrapp.jobs.lifecycle.v1)
+-------------------------------------------------------------------+
| Consumer Inbox (ReliableKafkaConsumerAdapter)                     |
| - Starts CONSUMER Span ("kafka.consume.job")                     |
| - Extracts traceId & correlationId into MDC Context               |
| - Idempotently commits inbox record and executes business handler |
+-------------------------------------------------------------------+
```

### 2. Core Tracing Components
* **`Tracer` & `DefaultTracer`:** API for starting, managing, and finishing spans with sampling and exporter dispatch.
* **`TraceSpan`:** OpenTelemetry-compatible span model capturing traceId, spanId, parentSpanId, kind, status, timestamps, and attributes.
* **`TraceContext`:** Thread-local holder ensuring zero leakage across thread returns.
* **`HttpTracePropagator`:** Dual W3C/B3 header extraction and injection.
* **`KafkaTracePropagator`:** Kafka record header injection and extraction.
* **`TraceContextDecorator`:** TaskDecorator ensuring MDC and TraceContext propagate to asynchronous `@Async` thread pools.\n