# Trace Context Propagation Policy

### 1. Primary Standard: W3C Trace Context
All services in HirrApp must use the W3C Recommendation format for the `traceparent` header:
```
traceparent: {version}-{trace_id}-{parent_id/span_id}-{trace_flags}
Example:     00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01
```
* `version`: Must be `00`.
* `trace_id`: 32-hex character lowercase string (16 bytes). Must not be all zeros.
* `parent_id/span_id`: 16-hex character lowercase string (8 bytes). Must not be all zeros.
* `trace_flags`: 2-hex character string. `01` indicates sampled, `00` not sampled.

### 2. Ingress Fallback: B3 Propagation
For legacy clients or upstream ingress controllers, `HttpTracePropagator` accepts:
* `X-B3-TraceId`: 16 or 32 hex characters. Left-padded to 32 hex if needed.
* `X-B3-SpanId`: 16 hex characters.
* `X-B3-Sampled`: `1` (true) or `0` (false).

### 3. Request Correlation vs Distributed Tracing
* **Trace ID:** Uniquely identifies the distributed graph of spans across network calls.
* **Correlation ID:** Identifies the user workflow or business command across potentially disparate transactions.
* **Causation ID:** Identifies the direct triggering event or operation that caused the current event.\n