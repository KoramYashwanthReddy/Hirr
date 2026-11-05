# Module 36 — Operational Runbook & Recovery Procedures

## 1. Overview

This runbook outlines incident response procedures for message broker outages, worker crashes, dead-letter floods, and consumer backpressure situations.

---

## 2. Standard Operating Procedures (SOP)

### SOP-36-01: Dead-Letter Flood Triage
**Symptom**: `messaging.dlq.active.count` alert fires (> 50 active dead letters).
1. Navigate to `/app/superadmin/messaging/` -> **Dead-Letter Queue (DLQ)** tab.
2. Filter by `Failure Category` to identify root causes:
   - If `DEPENDENCY_OUTAGE`: Check status of downstream vendor (e.g. Twilio, Stripe). Pause the corresponding consumer group under **Backpressure & Consumers** tab to halt failing retries.
   - If `PERMANENT_SCHEMA_VIOLATION`: Inspect payload. Contact engineering team if a recent microservice deployment introduced breaking schema changes.
   - If `PERMANENT_PAYLOAD_CORRUPT`: Click **Discard** to purge poison messages from active queues.
3. Once root cause is resolved, select affected items and click **Dry-Run Preview** to evaluate replay safety.
4. Execute **Live Replay** with an audit justification.

### SOP-36-02: Stuck Outbox Pending Events Recovery
**Symptom**: Outbox backlog growing; events remaining in `PENDING` longer than 15 minutes.
1. Open **Event Reconciliation** tab.
2. Click **Run Reconciliation** with `Scope: OUTBOX`, `Auto-Repair: ON`, and provide operational justification.
3. The engine automatically re-enqueues stuck pending events (`RE_ENQUEUE_OUTBOX`) and touches `available_at` to trigger publisher polling.
4. Monitor outbox backlog count to verify drain.

### SOP-36-03: Orphaned Worker Claim Reclamation
**Symptom**: Worker node crashed or was killed by OOM killer; events left locked in `PROCESSING` status.
1. Trigger reconciliation with `Scope: GLOBAL`.
2. The engine scans for events where `claim_until < now()`, clears `claim_token`, and resets status to `PENDING`.
3. Other healthy worker nodes automatically claim the liberated events.

