# MODULE 18 REMEDIATION BACKLOG

## Transactional Outbox Schema & Repository

**Current Status:** All Phase D Module 18 requirements satisfied. Zero blocking defects.

---

## Backlog Items & Future Phase Dependencies

| ID | Item Description | Severity | Target Module | Mitigation / Status |
| :--- | :--- | :---: | :---: | :--- |
| **REM-18-01** | Implement Kafka relay background worker with bounded batch polling | Medium | Module 19 | Prepared via `OutboxEventRepository` bounded queries and `claim_token` leasing. |
| **REM-18-02** | Configure dead-letter queue (DLQ) and poison-event quarantine | Medium | Module 19 | Schema already includes `status = 'DLQ'` and `failure_reason` column. |
| **REM-18-03** | Establish Kafka topic naming conventions and partition keys | Low | Module 20 | Outbox payload already stores `aggregateType` and `aggregateId` for deterministic partitioning. |
| **REM-18-04** | Consumer-side idempotency deduplication | Low | Module 21 | Schema already contains `outbox_consumer_inbox` table with unique constraint `(event_id, consumer_name)`. |\n