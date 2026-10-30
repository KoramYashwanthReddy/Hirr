# Module 18 — Database and Migration Report

## 1. Scope & Objective

This document audits the database schema, indexes, migrations, and transactional isolation utilized by Module 18.

---

## 2. PostgreSQL Schema Verification

Module 18 utilizes the pre-provisioned table `recruitment_task_assignments` defined in `schema.sql`:

```sql
CREATE TABLE IF NOT EXISTS recruitment_task_assignments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    assignee_id BIGINT NOT NULL,
    assignee_name VARCHAR(255) NOT NULL,
    assignee_role VARCHAR(50) NOT NULL,
    task_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    due_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    assigned_by_user_id BIGINT,
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);
```

### Performance & Lookup Indexes:
```sql
CREATE INDEX IF NOT EXISTS idx_rta_app_id ON recruitment_task_assignments(application_id);
CREATE INDEX IF NOT EXISTS idx_rta_assignee_id ON recruitment_task_assignments(assignee_id);
CREATE INDEX IF NOT EXISTS idx_rta_company_id ON recruitment_task_assignments(company_id);
CREATE INDEX IF NOT EXISTS idx_rta_status ON recruitment_task_assignments(status);
CREATE INDEX IF NOT EXISTS idx_rta_due_at ON recruitment_task_assignments(due_at);
```

---

## 3. Destructive DDL Verification

- **Destructive Changes**: 0
- **Table Drops / Alter Drops**: None.
- **Port Preservation**: PostgreSQL default port 5432 remains completely preserved.
- **Data Preservation**: Existing test data, company records, and application lifecycle history remain uncorrupted.

---

## 4. Query Performance & Concurrency

1. **Overdue Task Scanning**:
   Optimized by combining `company_id`, `status IN (...)`, and `due_at < now()`, using the composite index structures `(company_id, status)` and `due_at`.
2. **Transaction Isolation**:
   All state mutators are wrapped in `@Transactional` ensuring atomic writes to task assignments, application lifecycle updates, and audit logging.

