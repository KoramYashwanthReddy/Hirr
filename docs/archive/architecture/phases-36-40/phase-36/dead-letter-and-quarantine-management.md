# Module 36 — Dead-Letter & Quarantine Management

## 1. Overview

The Dead-Letter Queue (DLQ) subsystem guarantees that unprocessable messages are durably preserved, classified, and protected from infinite reprocessing loops. It transitions dead-lettered events into an operator-inspectable quarantine state.

---

## 2. Schema: `dead_letter_messages`

The dedicated PostgreSQL table stores:
- `dlq_id`: Unique canonical identifier (`dlq-UUID`).
- `event_id`: Correlation to the source domain event.
- `event_type`: Domain event classification (e.g., `JOB_POSTED`, `APPLICATION_SUBMITTED`).
- `failure_category`: Categorized reason (`TRANSIENT`, `PERMANENT_SCHEMA_VIOLATION`, etc.).
- `failure_reason`: Human-readable error message.
- `error_details`: Exception stack trace or diagnostic payload.
- `payload_preview`: Scrubbed JSON snapshot with sensitive secrets, passwords, tokens, and candidate PII masked to `[REDACTED]`.
- `status`: State machine value (`DEAD_LETTERED`, `QUARANTINED`, `REPLAY_PENDING`, `REPLAYING`, `REPLAYED`, `DISCARDED`).
- `replay_count`: Number of times replay was executed for this item.
- `last_replayed_at`: Timestamp of most recent replay execution.
- `last_replayed_by`: Operator email who authorized the replay.

---

## 3. Operational Lifecycle

```
[Outbox Retries Exhausted or Permanent Failure]
                       |
                       v
         [Status: DEAD_LETTERED]
         /                     \
        / (Operator Quarantine) \ (Poison Discard)
       v                         v
[Status: QUARANTINED]     [Status: DISCARDED]
       |
       v (Safe Replay Authorization)
[Status: REPLAY_PENDING]
       |
       v
[Status: REPLAYING]  ---> [Re-enqueued into outbox_events]
       |
       v
[Status: REPLAYED]
```

### Quarantine vs Discard
- **Quarantine**: Holds an ambiguous message in a separate operational holding area, preventing any automated worker from touching it while an engineer investigates the schema or business logic bug.
- **Discard**: Formally rejects a completely invalid, corrupted, or malicious payload, marking it `DISCARDED` and removing it from all active reconciliation scans and replay eligibility.

