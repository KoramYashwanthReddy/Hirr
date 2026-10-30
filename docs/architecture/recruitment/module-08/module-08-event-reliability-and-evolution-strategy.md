# HirrApp Module 08 — Event Reliability & Evolution Strategy

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-event-reliability-and-evolution-strategy.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Transactional Outbox Pattern Architecture

To eliminate the dual-write problem (where a database commit succeeds but message publishing to Kafka or Redis fails, or vice versa), all recruitment state transitions MUST record their events within the exact same ACID database transaction using the **Transactional Outbox Pattern**.

### 1.1 Outbox Table Schema & State Flow
Events are written to the verified `outbox_events` PostgreSQL table:

```
[Business Operation] ---> [Update Entity Table]
                   ---> [Insert into outbox_events (Status=PENDING)]
                   ---> [COMMIT Transaction]
                               |
                               v
                     [Outbox Poller / CDC Debezium]
                               |
                     +---------+---------+
                     |                   |
                     v                   v
              [Publish to Bus]    [Mark Status=PUBLISHED]
```

```sql
CREATE TABLE IF NOT EXISTS outbox_events (
    id UUID PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(128) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed_at TIMESTAMPTZ,
    error_message TEXT
);
CREATE INDEX idx_outbox_pending ON outbox_events (status, created_at) WHERE status = 'PENDING';
```

---

## 2. At-Least-Once Delivery & Idempotent Consumer Design

Asynchronous message brokers guarantee **At-Least-Once Delivery**. Network partitions, consumer crashes, or acknowledgment timeouts can cause an event to be delivered multiple times.

### 2.1 Idempotency Ledger Schema
Every consumer service maintains an `idempotency_records` table:

```sql
CREATE TABLE IF NOT EXISTS event_consumption_ledger (
    event_id UUID NOT NULL,
    consumer_group VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    consumed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (event_id, consumer_group)
);
```

### 2.2 Deduplication Processing Flow
1. Consumer receives event `evt-101` for consumer group `recruitment-notification-workers`.
2. Consumer starts a local database transaction.
3. Consumer attempts to insert `(evt-101, 'recruitment-notification-workers', ...)` into `event_consumption_ledger`.
4. If a `UniqueConstraintViolation` occurs, the event was already processed: consumer acknowledges the message immediately and skips duplicate execution.
5. If the insert succeeds, the business logic executes and the transaction commits.

---

## 3. Out-of-Order Event Handling & Version Gates

In distributed environments, `recruitment.application.stage_changed.v1` (Version 4) might arrive before Version 3 due to parallel partitions or transient consumer retries.

### 3.1 Strict Version Gating
All stateful entity consumers must compare the incoming event's `entityVersion` against the local read model:
- **Case 1 (`event.entityVersion == local.version + 1`):** Normal in-order processing. Apply state mutation and increment local version.
- **Case 2 (`event.entityVersion <= local.version`):** Stale or duplicate event. Acknowledge and discard without updating state.
- **Case 3 (`event.entityVersion > local.version + 1`):** Gap detected (out-of-order delivery).
  - The message is diverted to a temporary Redis holding buffer with a 15-second TTL.
  - If the missing version arrives, buffered events are released in sequence.
  - If TTL expires without the missing version, the entity is flagged for reconciliation via direct REST fetch from the producer.

---

## 4. Dead-Letter Queue (DLQ) & Retry Policy

When a transient error occurs during consumer processing (e.g. downstream notification API timeout or database deadlock):

### 4.1 Retry Strategy
- **Max Retries:** 5 attempts.
- **Backoff Algorithm:** Exponential backoff with full jitter:
  $$\text{Delay} = \min(\text{MaxDelay}, \text{BaseDelay} \times 2^{\text{retryCount}}) + \text{jitter}$$
  - Attempt 1: 1s
  - Attempt 2: 2s
  - Attempt 3: 4s
  - Attempt 4: 8s
  - Attempt 5: 16s

### 4.2 DLQ Escalation & Replay
If all 5 attempts fail:
1. The message is routed to the dedicated Dead-Letter Queue: `recruitment.<event_name>.dlq`.
2. A high-priority PagerDuty / Slack alert is triggered (`REC_DLQ_ALERT`).
3. An entry is recorded in the administrative DLQ table with full stack trace.
4. Support engineers can inspect the malformed payload and trigger replay via the Admin API:
   `POST /api/v1/admin/events/dlq/{id}/replay`.

---

## 5. Event Schema Evolution Rules

To ensure that producers can evolve their schemas without breaking running consumers across different service deployments, HirrApp enforces **Full Compatibility** rules managed via JSON Schema / Avro:

1. **Rule 1 — Backward Compatibility:** A newer schema version must be able to read data produced by an older schema version. (Fields cannot be removed; new required fields cannot be added).
2. **Rule 2 — Forward Compatibility:** An older schema version must be able to process data produced by a newer schema version. (Lenient parsing: extra fields must be ignored).
3. **Rule 3 — Default Values:** Any new field added to an existing event schema must specify a default value.
4. **Rule 4 — Major Versioning:** If a breaking change is unavoidable (e.g. restructuring core payload hierarchy), a new event type name must be introduced (e.g. `recruitment.application.stage_changed.v2`). The producer must publish both `v1` and `v2` during the transition period until all consumers have migrated.

---

**Next Artifact:** `module-08-frontend-api-integration-contract.md`

