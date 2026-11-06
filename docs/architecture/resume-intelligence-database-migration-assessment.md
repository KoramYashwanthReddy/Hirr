# HirrApp Enterprise Resume Intelligence & Profile Enrichment
## Database and Migration Impact Assessment — Module 01

**Document ID:** DB-MIG-ASSESS-001  
**Target Engine:** PostgreSQL 16  
**Status:** AUDITED & BASELINED  
**Date:** 2026-11-05  

---

### 1. Module 01 Database Discipline

**Design Principle:** Module 01 introduces **zero schema migrations or persistent tables**.

Architecture readiness status is dynamically computed from live Spring beans, runtime memory statistics, and database connectivity pings. No state is artificially persisted to disk or relational tables for Module 01, keeping the database pristine and avoiding speculative schema pollution.

---

### 2. Reusable Existing Tables

HirrApp's PostgreSQL schema (`src/main/resources/schema.sql` up to V146) provides robust domain tables directly reusable by subsequent modules:

1. **`user_documents`:**
   * Contains file metadata, storage paths, file sizes, SHA-256 checksums, and malware scanning statuses (`CLEAN`, `INFECTED`, `QUARANTINED`).
2. **`user_profiles`, `user_experiences`, `user_educations`, `user_skills`, `user_certifications`:**
   * Authoritative candidate profile records. Auto-enrichment in Module 16 directly populates these tables upon candidate approval.
3. **`skills`:**
   * Master skill catalogue table seeded via `SkillCatalogueInitializer.java`.
4. **`candidate_job_matches`:**
   * Stores 7-dimension match scores and missing skill JSON.
5. **`outbox_events`:**
   * Stores transactional outbox envelopes for durable, asynchronous processing.

---

### 3. Required Planned Migration for Module 04

The database audit identified two schema extensions required for persistence and candidate review, planned for **Module 04 (Resume Parsing Domain Model, Persistence & Versioning)**:

**Migration File:** `src/main/resources/db/manual/V147_1__resume_parsing_intelligence.sql`

```sql
-- 1. Extend user_documents with parsing lifecycle status
ALTER TABLE user_documents 
    ADD COLUMN IF NOT EXISTS parsing_status VARCHAR(30) DEFAULT 'UNPARSED',
    ADD COLUMN IF NOT EXISTS parsed_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS parser_version VARCHAR(20),
    ADD COLUMN IF NOT EXISTS parsing_error_message TEXT;

CREATE INDEX IF NOT EXISTS idx_user_documents_parsing_status 
    ON user_documents(parsing_status);

-- 2. Staging / Review table for candidate review before profile enrichment
CREATE TABLE IF NOT EXISTS candidate_resume_extractions (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    raw_extracted_text TEXT,
    parsed_payload_json JSONB NOT NULL,
    review_status VARCHAR(30) DEFAULT 'PENDING_APPROVAL',
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_resume_extractions_candidate_status 
    ON candidate_resume_extractions(candidate_id, review_status);
```

