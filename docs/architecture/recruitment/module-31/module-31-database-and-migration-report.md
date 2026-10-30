# Module 31: Database & Migration Report

## 1. Migration Overview
Module 31 introduces database migration script `V105_1__recruitment_distributed_consistency_and_recovery.sql` and appends Section 95 to `schema.sql`.

- **Target Engine:** PostgreSQL 15+ (port 5432)
- **Migration Location:** `src/main/resources/db/manual/V105_1__recruitment_distributed_consistency_and_recovery.sql`
- **Schema Script:** `src/main/resources/schema.sql` (Section 95)
- **Destructive DDL:** None. All migrations are strictly additive (`CREATE TABLE IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`).

---

## 2. Migration DDL: `V105_1__recruitment_distributed_consistency_and_recovery.sql`

```sql
-- V105_1__recruitment_distributed_consistency_and_recovery.sql
-- Module 31: Recruitment Distributed Consistency, Compensation & Recovery

CREATE TABLE IF NOT EXISTS recruitment_reconciliation_logs (
    id BIGSERIAL PRIMARY KEY,
    reconciliation_type VARCHAR(64) NOT NULL,
    entity_id BIGINT NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    discrepancy_details TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    remediation_action VARCHAR(64),
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_recruitment_reconciliation_type_status 
    ON recruitment_reconciliation_logs(reconciliation_type, status);

CREATE INDEX IF NOT EXISTS idx_recruitment_reconciliation_entity 
    ON recruitment_reconciliation_logs(entity_type, entity_id);

CREATE INDEX IF NOT EXISTS idx_recruitment_reconciliation_created_at 
    ON recruitment_reconciliation_logs(created_at);
```

---

## 3. Storage & Indexing Rationale
1. **`BIGSERIAL PRIMARY KEY`**: Accommodates high-volume automated reconciliation logging across enterprise multi-tenant workloads.
2. **Composite Index `(reconciliation_type, status)`**: Accelerates queries for active/unresolved discrepancies by type.
3. **Entity Index `(entity_type, entity_id)`**: Enables immediate retrieval of historical reconciliation and compensation events for any given domain entity.
4. **Timestamp Index `(created_at)`**: Powers time-windowed metrics, sweep cutoff queries, and compliance retention purging.

---

## 4. Reused Infrastructure Tables
- **`saga_instances` & `saga_steps`**: Persists multi-step orchestration context.
- **`outbox_events` & `outbox_consumer_inbox`**: Persists transactional event streams and deduplication windows.
- **`external_calendar_events`**: Tracks third-party sync states and retry metadata.
- **`job_offers`, `final_hiring_confirmations`, `pre_hire_workflows`, `job_applications`**: Authoritative domain tables.

