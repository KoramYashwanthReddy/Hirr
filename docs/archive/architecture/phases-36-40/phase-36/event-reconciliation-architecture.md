# Module 36 — Event Reconciliation Architecture

## 1. Overview

In distributed architectures with transactional outbox tables, message brokers, and consumer inbox caches, temporary network partitions or worker crashes can lead to state divergence. The Event Reconciliation Engine provides automated detection and safe self-healing across Outbox, Inbox, and Dead-Letter records.

---

## 2. Inconsistency Taxonomy & Repair Actions

| Inconsistency Type | Severity | Condition Detected | Automated Repair Action |
| :--- | :--- | :--- | :--- |
| `ORPHANED_OUTBOX_PROCESSING` | `HIGH` | Outbox event remains in `PROCESSING` but worker lease `claim_until` has expired. | `RECLAIM_LEASE`: Reset `status = PENDING`, `claim_token = null`, `claim_until = null`, `available_at = now()`. |
| `STUCK_OUTBOX_PENDING` | `MEDIUM` | Outbox event in `PENDING` status for longer than lookback threshold (e.g. >15 min) without being claimed. | `RE_ENQUEUE_OUTBOX`: Touch `available_at = now()` to force poller re-evaluation. |
| `OUTBOX_DEAD_LETTER` | `HIGH` | Outbox event marked `DEAD_LETTER` but missing corresponding entry in `dead_letter_messages`. | `TRIGGER_REPLAY`: Ingest and record into `dead_letter_messages` table with failure metadata. |
| `STUCK_INBOX_PROCESSING` | `HIGH` | Consumer inbox entry remains in `PROCESSING` status but `lease_until` has passed. | `RECLAIM_LEASE`: Transition inbox status to `FAILED`, allowing consumer idempotency retry. |
| `UNCONSUMED_OUTBOX` | `MEDIUM` | Outbox event marked `PROCESSED` but required downstream consumers have not registered inbox processing. | `MANUAL_INVESTIGATION_REQUIRED`: Flagged for administrative inspection. |

---

## 3. Reconciliation Schema

### Run Metadata: `event_reconciliation_runs`
- `run_id`: Unique run identifier (`recon-UUID`).
- `scope`: `GLOBAL`, `OUTBOX`, `INBOX`, `TENANT`.
- `status`: `STARTED`, `IN_PROGRESS`, `COMPLETED`, `COMPLETED_WITH_INCONSISTENCIES`, `FAILED`.
- `checkpoint_timestamp`: Snapshot cutoff time.
- Metrics: `records_inspected`, `consistent_count`, `inconsistent_count`, `repaired_count`, `unresolved_count`.
- `initiated_by`: Operator email or `SYSTEM_SCHEDULED`.
- `justification`: Mandatory business reason.

### Run Items: `event_reconciliation_items`
- `item_ref`: Unique reference for the inconsistency (`item-UUID`).
- `inconsistency_type`: Canonical enum.
- `severity`: `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`.
- `source_table`: Table containing discrepancy (`outbox_events`, `outbox_consumer_inbox`, `dead_letter_messages`).
- `source_record_id`: Primary key of diverging record.
- `repair_action`: Strategy used (`RECLAIM_LEASE`, `RE_ENQUEUE_OUTBOX`, etc.).
- `repair_status`: `PENDING`, `REPAIRED`, `MANUAL_REQUIRED`, `UNREPAIRABLE`.

