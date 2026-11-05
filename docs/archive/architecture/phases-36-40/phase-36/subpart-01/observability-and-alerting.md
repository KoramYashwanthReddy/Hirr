# Module 36 — Observability & Alerting

## 1. Overview

Reliable messaging requires real-time observability across queuing delays, worker thread pools, failure rates, and dead-letter volumes. Module 36 integrates with HirrApp's centralized observability framework (Module 34) and Micrometer metric registries.

---

## 2. Key Metrics Exported

| Metric Name | Type | Description | Alert Threshold |
| :--- | :--- | :--- | :--- |
| `messaging.outbox.pending.count` | Gauge | Current number of unconsumed outbox events in `PENDING` state. | Warning > 500; Critical > 2000 |
| `messaging.outbox.oldest.age.seconds` | Gauge | Age in seconds of the oldest pending outbox event. | Warning > 300s (5m); Critical > 1800s (30m) |
| `messaging.dlq.active.count` | Gauge | Total count of dead-letter messages in `DEAD_LETTERED` state. | Warning > 10; Critical > 50 |
| `messaging.backpressure.load_factor` | Gauge | Concurrency saturation factor (0.0 to 1.0). | Warning > 0.85; Critical > 0.95 |
| `messaging.reconciliation.inconsistencies` | Counter | Total discrepancies detected during reconciliation scans. | Warning > 0 |
| `messaging.replays.executed` | Counter | Total number of replayed dead letters. | SRE audit tracking |

---

## 3. Distributed Tracing & Correlation

Every event envelope carries:
- `trace_id`: W3C distributed trace identifier.
- `correlation_id`: Original HTTP request or workflow trigger identifier.
- `causation_id`: Immediate upstream event or command ID that prompted this message.

When a message fails and is dead-lettered, `trace_id` and `correlation_id` are persisted in `dead_letter_messages`. Replay events inherit the original correlation context, allowing end-to-end tracing across distributed microservices.

