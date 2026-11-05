# Email Provider Observability, Telemetry & Audit Specifications

## 1. Metrics & Micrometer Instrumentation

Email provider adapters and routing operations are instrumented via Micrometer, exposed through `/actuator/prometheus` under controlled cardinality dimensions.

### 1.1 Canonical Metrics

1. **`hyrrapp_email_provider_submissions_total`** (Counter)
   - Dimensions: `provider_id`, `state` (`ACCEPTED`, `RETRYABLE_FAILURE`, `PERMANENT_FAILURE`, `UNKNOWN_OUTCOME`, `SIMULATED_SANDBOX`), `error_code`.
   - Used for provider SLO tracking, success rates, and real-time failure triage.

2. **`hyrrapp_email_provider_latency_seconds`** (Timer / DistributionSummary)
   - Dimensions: `provider_id`.
   - Tracks round-trip latency (p50, p95, p99) of external provider API invocations.

3. **`hyrrapp_email_provider_failovers_total`** (Counter)
   - Dimensions: `primary_provider`, `secondary_provider`, `error_code`.
   - Counts automatic failover events from degraded primary to secondary connector.

4. **`hyrrapp_email_provider_rate_limits_total`** (Counter)
   - Dimensions: `provider_id`.
   - Counts 429 rate limit rejections and throttle engagements.

### 1.2 Bounded Cardinality Safeguards
* **Forbidden Dimensions**: Recipient email addresses, user IDs, tenant IDs, email subjects, or raw exception stack traces must **never** appear as Prometheus metric tags.
* Only low-cardinality enums (`provider_id`, `state`, `error_code`) are permitted.

---

## 2. Distributed Tracing & Structured Logging

- Provider calls propagate W3C distributed trace context (`traceId`, `spanId`, `correlationId`).
- Log format:
  ```json
  {
    "timestamp": "2026-11-01T01:54:20Z",
    "level": "INFO",
    "thread": "email-delivery-worker-1",
    "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
    "spanId": "00f067aa0ba902b7",
    "deliveryRequestId": "deliv-8921",
    "providerId": "SENDGRID",
    "providerMessageId": "sg-msg-test-998877",
    "submissionState": "ACCEPTED",
    "latencyMs": 142
  }
  ```
- **Redaction**: All headers containing `Bearer`, `apikey`, or `password` are sanitized before logging.

