# Module 30 — Poison Event & Dead Letter Recovery

## 1. Poison Event Definition & Dangers

A **Poison Event** is a message that cannot be processed successfully regardless of how many times it is retried. Examples include:
- Corrupted JSON payload that crashes the deserializer.
- Payload missing mandatory domain attributes (e.g. `applicationId == null`).
- Security violation (e.g. forged tenant identifier).
- Business validation failure (e.g. attempting to hire a candidate whose application was already rejected).

If unhandled, poison events cause continuous consumer crashes, partition starvation, and catastrophic cascading failures across worker clusters.

---

## 2. Quarantine Isolation Architecture

Module 30 provides strict poison event isolation:
1. When `isTransient(error)` evaluates to `false`, the consumer inbox IMMEDIATELY transitions the record to `QUARANTINED`.
2. Attempt count remains at 1 (preventing futile retries).
3. The exact diagnostic stack trace is saved to `last_error`.
4. The message is logged at `ERROR` level with MDC context.
5. In Kafka mode, the message is mirrored to `<topic>.dlq` and the partition offset is safely acknowledged so healthy queue processing continues unabated.

---

## 3. Zero Silent Data Loss Guarantee

Under NO circumstances is an unprocessable event discarded silently. The complete envelope payload, headers, metadata, and failure error trace remain durably persisted in PostgreSQL `outbox_consumer_inbox`. Operators can inspect the full failure payload via `GET /api/v1/recruiter/consumer-inbox/quarantined` and resolve the root cause.
