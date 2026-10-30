# Module 19 — Database and Migration Report

## 1. Scope & Objective

This report details the PostgreSQL schema changes, table structures, constraints, indexes, and migration scripts implemented for Module 19.

---

## 2. Table Definition: `application_documents`

Module 19 introduces the `application_documents` table to track point-in-time documents, attachments, and qualification evidence:

```sql
CREATE TABLE IF NOT EXISTS application_documents (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_document_id BIGINT REFERENCES user_documents(id) ON DELETE SET NULL,
    document_category VARCHAR(50) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_reference VARCHAR(500) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    file_checksum VARCHAR(64),
    verification_status VARCHAR(50) NOT NULL DEFAULT 'UNVERIFIED',
    verified_by_user_id BIGINT REFERENCES users(id),
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    verification_notes VARCHAR(1000),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 2.1 Indexing Strategy
To optimize high-throughput recruiter retrieval and candidate filtering:
```sql
CREATE INDEX IF NOT EXISTS idx_app_docs_app_id ON application_documents(application_id);
CREATE INDEX IF NOT EXISTS idx_app_docs_company_id ON application_documents(company_id);
CREATE INDEX IF NOT EXISTS idx_app_docs_candidate_id ON application_documents(candidate_id);
CREATE INDEX IF NOT EXISTS idx_app_docs_category ON application_documents(document_category);
CREATE INDEX IF NOT EXISTS idx_app_docs_verif_status ON application_documents(verification_status);
```

---

## 3. Migration Files & Schema Synchronisation

1. **Manual Script**:
   - [`src/main/resources/db/manual/V93_1__recruitment_document_and_evidence_management.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V93_1__recruitment_document_and_evidence_management.sql)
2. **Canonical Schema**:
   - Synchronized in [`src/main/resources/schema.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/schema.sql) under Module 19 section with standard delimiter `^^^`.

---

## 4. Safety & Integrity Invariants

- **PostgreSQL Port 5432**: Maintained without alteration.
- **No Destructive Operations**: No `DROP TABLE`, `TRUNCATE`, or destructive alters.
- **Referential Integrity**: Cascading deletes apply to `application_id`, `company_id`, and `candidate_id` to prevent orphan attachments. If an underlying `user_document` is cleaned up, `user_document_id` is set to `NULL` (`ON DELETE SET NULL`), retaining the application document record and physical storage reference intact.

