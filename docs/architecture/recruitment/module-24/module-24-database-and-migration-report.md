# Module 24 — Database & Migration Safety Report

## 1. Schema Alterations & Additions

All database modifications have been applied non-destructively:
- PostgreSQL default port **5432** was preserved throughout all operations.
- Zero tables dropped or truncated.
- Additions are safe, idempotent, and backward compatible.

### 1.1 Extended Table: `hiring_decisions`

```sql
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS workflow_status VARCHAR(50) DEFAULT 'PENDING_APPROVAL';
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS decision_type VARCHAR(50);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS submitted_by_user_id BIGINT REFERENCES users(id);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS is_superseded BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS superseded_by_id BIGINT REFERENCES hiring_decisions(id);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS superseded_decision_id BIGINT REFERENCES hiring_decisions(id);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_salary NUMERIC(15,2);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_currency VARCHAR(10);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_title VARCHAR(150);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS evidence_summary TEXT;
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS aggregate_evaluation_score NUMERIC(4,2);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS consensus_recommendation VARCHAR(50);

CREATE INDEX IF NOT EXISTS idx_hd_workflow_status ON hiring_decisions(workflow_status);
CREATE INDEX IF NOT EXISTS idx_hd_is_superseded ON hiring_decisions(is_superseded);
```

### 1.2 New Table: `hiring_decision_actions`

```sql
CREATE TABLE IF NOT EXISTS hiring_decision_actions (
    id BIGSERIAL PRIMARY KEY,
    decision_id BIGINT NOT NULL REFERENCES hiring_decisions(id) ON DELETE CASCADE,
    action_type VARCHAR(50) NOT NULL,
    actor_id BIGINT NOT NULL REFERENCES users(id),
    actor_name VARCHAR(150),
    actor_email VARCHAR(255),
    actor_role VARCHAR(50),
    previous_status VARCHAR(50),
    new_status VARCHAR(50),
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hda_decision_id ON hiring_decision_actions(decision_id);
CREATE INDEX IF NOT EXISTS idx_hda_actor_id ON hiring_decision_actions(actor_id);
CREATE INDEX IF NOT EXISTS idx_hda_created_at ON hiring_decision_actions(created_at);
```

---

## 2. Migration Files Updated

1. `src/main/resources/schema.sql`: Appended Module 24 DDL statements with `^^^` delimiters.
2. `src/main/resources/db/manual/V98_1__hiring_decisions_and_approval_workflow.sql`: Standalone manual migration script for DBA execution.

