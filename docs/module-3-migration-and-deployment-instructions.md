# Module 3 — Migration and Deployment Instructions

## Deployment Workflow & PostgreSQL Execution

### Pre-Deployment Checklist
1. Ensure PostgreSQL database instance is running (version 14, 15, or 16).
2. Validate that environment variables (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`) point to the authoritative database.
3. Verify that `spring.sql.init.schema-locations` is configured with `classpath:schema.sql` and delimiter `^^^`.
4. Ensure `spring.jpa.hibernate.ddl-auto` is set to `validate`.

---

## Deployment Steps

### 1. Automated Execution via Application Startup
When the application starts:
- Spring Boot's SQL initialization executes `schema.sql`. The Module 3 migration block contains `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` and `CREATE INDEX IF NOT EXISTS`.
- `SuperAdminInitializer.java` executes idempotent `ALTER TABLE` checks at runtime.
- Hibernate verifies that JPA entities match the database schema.

### 2. Manual Execution (DBA Pre-Migration Alternative)
If executing directly in PostgreSQL CLI (`psql`) prior to rolling out new application jars:
```sql
-- 1. company_verification_cases
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS workflow_version_id BIGINT;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS decision_reason TEXT;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS final_decision_at TIMESTAMP;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_at TIMESTAMP;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_by VARCHAR(100);
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_reason TEXT;

CREATE INDEX IF NOT EXISTS idx_verif_cases_wf_ver ON company_verification_cases(workflow_version_id);
CREATE INDEX IF NOT EXISTS idx_verif_cases_comp_status ON company_verification_cases(company_id, status);

-- 2. verification_stages
CREATE INDEX IF NOT EXISTS idx_verif_stages_key ON verification_stages(stage_key);

-- 3. verification_audit_events
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS verification_stage_id BIGINT;
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS actor_id BIGINT;
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS actor_type VARCHAR(40) DEFAULT 'USER';
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS previous_status VARCHAR(50);
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS new_status VARCHAR(50);
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS reason TEXT;
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_verif_audit_stage_id ON verification_audit_events(verification_stage_id);
CREATE INDEX IF NOT EXISTS idx_verif_audit_created ON verification_audit_events(created_at DESC);

-- 4. verification_reviews
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS verification_stage_id BIGINT;
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS stage_key VARCHAR(60);
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS decision_type VARCHAR(60);
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS internal_notes TEXT;
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS applicant_feedback TEXT;
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS associated_evidence_ids TEXT;

CREATE INDEX IF NOT EXISTS idx_verif_reviews_stage_id ON verification_reviews(verification_stage_id);
CREATE INDEX IF NOT EXISTS idx_verif_reviews_created ON verification_reviews(created_at DESC);

-- 5. verification_documents
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS evidence_category VARCHAR(60);
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS validation_status VARCHAR(40) DEFAULT 'PENDING_SCAN';
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS is_archived BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_verif_docs_stage_id ON verification_documents(verification_stage_id);
CREATE INDEX IF NOT EXISTS idx_verif_docs_type ON verification_documents(document_type);
```

---

## Rollback and Recovery Considerations
- All migrations are strictly non-destructive additions (`ADD COLUMN IF NOT EXISTS`).
- Existing application code and earlier builds remain fully functional if rolled back because no columns or tables were removed or renamed.
- To reverse the schema changes if necessary:
  ```sql
  DROP INDEX IF EXISTS idx_verif_cases_wf_ver;
  DROP INDEX IF EXISTS idx_verif_cases_comp_status;
  DROP INDEX IF EXISTS idx_verif_stages_key;
  DROP INDEX IF EXISTS idx_verif_audit_stage_id;
  DROP INDEX IF EXISTS idx_verif_audit_created;
  DROP INDEX IF EXISTS idx_verif_reviews_stage_id;
  DROP INDEX IF EXISTS idx_verif_reviews_created;
  DROP INDEX IF EXISTS idx_verif_docs_stage_id;
  DROP INDEX IF EXISTS idx_verif_docs_type;
  -- Note: Columns can remain safely in place without affecting previous code.
  ```
