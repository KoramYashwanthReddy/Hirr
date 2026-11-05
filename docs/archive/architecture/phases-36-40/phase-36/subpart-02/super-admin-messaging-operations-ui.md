# Module 36 — Super Admin Messaging Operations UI

## 1. Overview

The Super Admin Messaging Operations UI (`/app/superadmin/messaging/`) gives platform Site Reliability Engineers and Super Administrators real-time visibility and emergency intervention capabilities over the messaging infrastructure.

---

## 2. Key UI Capabilities

### 1. Unified Operational Dashboard
- **Broker Status Pill**: Real-time health indicator (`UP`, `DEGRADED`, `DOWN`).
- **Outbox Backlog**: Total pending outbox events awaiting poller pickup.
- **Active DLQ Messages**: Count of dead-lettered messages awaiting operator triage.
- **Backpressure Mode**: System throttling state (`HEALTHY` vs `THROTTLED`).
- **Reconciliation Status**: Result of most recent scheduled or manual reconciliation run.

### 2. Dead-Letter Queue (DLQ) Explorer
- Filterable by Status (`DEAD_LETTERED`, `QUARANTINED`, `REPLAY_PENDING`, `REPLAYED`, `DISCARDED`) and Failure Category (`TRANSIENT`, `PERMANENT_SCHEMA_VIOLATION`, etc.).
- Modal payload inspection showing sanitized payload preview with PII and tokens safely redacted.
- One-click actions: Quarantine, Discard, Inspect, Replay.

### 3. Safe Replay Studio
- **Dry-Run Preview**: Simulates replay and computes risk factors before executing changes.
- **Side-Effect Warnings**: Alerts operators if the event involves payments or customer emails.
- **Mandatory Justification**: Requires a documented operational reason before replaying.

### 4. Backpressure & Consumer Groups Monitor
- Real-time in-flight worker count, concurrency saturation gauge, PostgreSQL pool health, and Redis health.
- Individual pause and resume controls for consumer groups (`notifications`, `billing_sync`, `automation_rules`, `search_indexer`).

### 5. Event Reconciliation Console
- Trigger manual reconciliation runs with custom lookback envelopes (e.g. 24 hours, 7 days) and auto-repair toggle.
- Drill-down inspector showing individual detected discrepancies and one-click manual repair triggers.

