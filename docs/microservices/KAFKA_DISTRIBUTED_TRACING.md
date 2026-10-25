# Kafka Distributed Tracing & Messaging Propagation

### 1. Header Standard for Kafka Records
Kafka messages carry tracing context in their record headers:
| Header Name | Value Format | Purpose |
| :--- | :--- | :--- |
| `traceparent` | `00-{traceId}-{spanId}-{flags}` | Propagates active distributed trace to consumer |
| `X-Correlation-ID` | Sanitized alphanumeric string | Preserves business workflow correlation |
| `X-Causation-ID` | Unique parent eventId | Identifies causal predecessor |

### 2. Asynchronous Boundary Semantics
* Producers create a `SpanKind.PRODUCER` span before publishing to Kafka.
* Consumers extract the `traceparent` from headers and create a `SpanKind.CONSUMER` span.
* The consumer span adopts the producer's `traceId` as its own and sets `parentSpanId` to the producer's `spanId`.
* Because messaging is asynchronous, the consumer span execution is uncoupled from the producer's completion.

### 3. Error and Dead-Letter Tracing
When consumer processing fails:
* The consumer span is marked `SpanStatus.ERROR` with exception type and message.
* Handoff to the paired `.dlq` topic propagates the same `traceparent` and `correlationId`, maintaining complete visibility across poison-event triage.\n