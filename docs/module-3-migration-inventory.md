# Module 3 — Migration Inventory

## Project Migration Architecture
The HirrApp platform uses `schema.sql` (delimited with `^^^`) executed at application startup via `spring.sql.init.schema-locations` combined with `SuperAdminInitializer.java` runtime idempotent database bootstrap (`jdbcTemplate.execute(...)`) and Hibernate `ddl-auto: validate`.

No secondary migration framework (such as Flyway or Liquibase) was introduced, maintaining absolute consistency with the existing modular monolith codebase.

---

## Complete Inventory of Module 3 Schema Migrations

### 1. `company_verification_cases` Enhancements
```sql
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS workflow_version_id BIGINT;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS decision_reason TEXT;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS final_decision_at TIMESTAMP;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_at TIMESTAMP;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_by VARCHAR(100);
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_reason TEXT;

CREATE INDEX IF NOT EXISTS idx_verif_cases_wf_ver ON company_verification_cases(workflow_version_id);
CREATE INDEX IF NOT EXISTS idx_verif_cases_comp_status ON company_verification_cases(company_id, status);
```
- **Rationale**: Binds every verification case to its immutable governing workflow version, captures reopening justification, and establishes composite indexes for performant tenant status filtering.

### 2. `verification_stages` Enhancements
```sql
CREATE INDEX IF NOT EXISTS idx_verif_stages_key ON verification_stages(stage_key);
```
- **Rationale**: Accelerates stage lookup by stable business key during submission, validation, and prerequisite verification.

### 3. `verification_audit_events` Enhancements
```sql
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS verification_stage_id BIGINT;
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS actor_id BIGINT;
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS actor_type VARCHAR(40) DEFAULT 'USER';
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS previous_status VARCHAR(50);
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS new_status VARCHAR(50);
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS reason TEXT;
ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_verif_audit_stage_id ON verification_audit_events(verification_stage_id);
CREATE INDEX IF NOT EXISTS idx_verif_audit_created ON verification_audit_events(created_at DESC);
```
- **Rationale**: Upgrades audit logging to capture granular before/after status transitions, actor classification, request tracing tokens, and stage pointers.

### 4. `verification_reviews` Enhancements
```sql
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS verification_stage_id BIGINT;
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS stage_key VARCHAR(60);
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS decision_type VARCHAR(60);
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS internal_notes TEXT;
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS applicant_feedback TEXT;
ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS associated_evidence_ids TEXT;

CREATE INDEX IF NOT EXISTS idx_verif_reviews_stage_id ON verification_reviews(verification_stage_id);
CREATE INDEX IF NOT EXISTS idx_verif_reviews_created ON verification_reviews(created_at DESC);
```
- **Rationale**: Isolates internal compliance deliberations from customer-facing directives (`applicant_feedback`) and links reviews to specific stages.

### 5. `verification_documents` Enhancements
```sql
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS evidence_category VARCHAR(60);
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS validation_status VARCHAR(40) DEFAULT 'PENDING_SCAN';
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS is_archived BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_verif_docs_stage_id ON verification_documents(verification_stage_id);
CREATE INDEX IF NOT EXISTS idx_verif_docs_type ON verification_documents(document_type);
```
- **Rationale**: Adds technical antivirus/validation status tracking, logical evidence categorizations, and safe archiving for superseded documents.

---

## Idempotency and Non-Destructive Guarantees
- Every statement uses `IF NOT EXISTS` constructs.
- No existing columns, constraints, or tables are dropped.
- Existing records in production remain 100% intact and default values prevent null pointer exceptions.
- Executed automatically at application bootstrap in both `schema.sql` and `SuperAdminInitializer.java`.
