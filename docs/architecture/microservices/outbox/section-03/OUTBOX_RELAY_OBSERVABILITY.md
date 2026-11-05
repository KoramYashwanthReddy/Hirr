# OUTBOX RELAY OBSERVABILITY

## Module 19: Telemetry, Structured Logging & Health Contracts

---

## 1. Operational Metrics

The relay exposes low-cardinality atomic metrics suitable for Prometheus / Micrometer scraping:

| Metric Name | Type | Description |
| :--- | :--- | :--- |
| `hyrrapp.outbox.published.success` | Counter | Cumulative successfully published events |
| `hyrrapp.outbox.published.failure` | Counter | Cumulative transient publication failures |
| `hyrrapp.outbox.deadletter` | Counter | Cumulative events routed to dead-letter (poison) |
| `hyrrapp.outbox.claims.reclaimed` | Counter | Expired worker claims recovered |
| `hyrrapp.outbox.replayed` | Counter | Poisoned events manually replayed by operators |
| `hyrrapp.outbox.permanent.failure` | Counter | Immediate non-retryable poison events |

---

## 2. Structured Logging Guidelines

All relay log events include structured MDC context:
* `eventId`: Unique event UUID
* `eventType`: Canonical event type
* `aggregateType`: Domain aggregate
* `aggregateId`: Entity identifier
* `attemptCount`: Current dispatch attempt
* `claimToken`: Worker lease token

### Security Invariants:
* Passwords, auth tokens, session IDs, and full payloads are strictly excluded from logs.
* Stack traces are sanitized and bounded to 500 characters in database failure fields.\n