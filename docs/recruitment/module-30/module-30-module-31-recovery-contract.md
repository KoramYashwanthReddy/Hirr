# Module 30 — Module 31 Recovery Contract

## 1. Relationship Between Module 30 and Module 31

- **Module 30 (This Module)**: Owns consumer-side idempotency, 3-tier inbox management, message ingestion, failure classification, and local atomic transaction execution.
- **Module 31 (Upcoming)**: Owns distributed Saga Orchestration, multi-step transaction coordinators, and compensating distributed rollback actions.

---

## 2. Contractual Handoff Points

1. **Inbox Records as Saga Step Evidence**:
   - Module 31's Saga Coordinator reads `outbox_consumer_inbox` records (`status = 'PROCESSED'`) to verify that a particular saga step has committed successfully.
2. **Dead-Letter & Quarantined Events as Compensation Triggers**:
   - If an event reaches `DEAD_LETTER` or `QUARANTINED`, Module 31 can inspect the record via `findByIdAndTenantId` and trigger compensating actions (e.g., reverting an offer status or unlocking compensation budget).
3. **Idempotent Compensation Execution**:
   - Compensating transactions dispatched by Module 31 will themselves be routed through Module 30's `RecruitmentConsumerCoordinator`, guaranteeing that compensating actions are also strictly idempotent.
