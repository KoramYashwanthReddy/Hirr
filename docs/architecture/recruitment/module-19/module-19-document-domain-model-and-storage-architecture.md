# Module 19 — Document Domain Model & Storage Architecture Report

## 1. Scope & Objective

This report specifies the entity relational schema, storage topologies, metadata mappings, and consistency models governing recruitment documents in HirrApp.

---

## 2. Canonical Relational Models

Recruitment documents in HirrApp operate under a clear two-tier model:

```mermaid
erDiagram
    USERS ||--o{ USER_DOCUMENTS : owns_profile_docs
    USERS ||--o{ JOB_APPLICATIONS : submits
    COMPANIES ||--o{ JOB_APPLICATIONS : receives
    JOB_APPLICATIONS ||--o{ APPLICATION_DOCUMENTS : binds_attachments
    USER_DOCUMENTS ||--o| APPLICATION_DOCUMENTS : snapshots_reference
    JOB_APPLICATIONS ||--o| USER_DOCUMENTS : primary_resume_reference

    USER_DOCUMENTS {
        bigint id PK
        bigint user_id FK
        varchar original_filename
        varchar storage_reference
        varchar category
        varchar mime_type
        bigint file_size
        varchar file_checksum
        boolean is_primary
        int version
        boolean is_active
        varchar scan_status
        bigint parent_document_id
    }

    APPLICATION_DOCUMENTS {
        bigint id PK
        bigint application_id FK
        bigint company_id FK
        bigint candidate_id FK
        bigint user_document_id FK
        varchar document_category
        varchar original_filename
        varchar storage_reference
        varchar mime_type
        bigint file_size
        varchar file_checksum
        varchar verification_status
        bigint verified_by_user_id
        timestamp verified_at
        varchar verification_notes
        boolean is_active
    }
```

### 2.1 Profile Documents (`user_documents`)
- **Lifecycle**: Candidate-owned master library. Includes current active resumes, historical resume versions, cover letter templates, and portfolio files.
- **Snapshot Role**: Referenced by `job_applications.resume_document_id`. Modifying or deactivating a master resume creates a new version or flags `is_active = false`, never mutating historical application links.

### 2.2 Application Documents & Evidence (`application_documents`)
- **Lifecycle**: Bound to a specific `JobApplication` and `Company`.
- **Categories**:
  * `RESUME`: Application resume copy or snapshot.
  * `COVER_LETTER`: Application-specific motivation statement.
  * `APPLICATION_ATTACHMENT`: General requested collateral.
  * `QUALIFICATION_CERTIFICATE`: Formal degree or vocational diploma.
  * `PROFESSIONAL_CERTIFICATION`: Industry certifications (e.g. AWS, CISSP).
  * `EDUCATION_EVIDENCE`: Academic transcripts or enrollment verification.
  * `ASSESSMENT_EVIDENCE`: Candidate-submitted test exercises or work samples.
  * `INTERVIEW_EVIDENCE`: Interview assignments or presentation decks.
  * `OFFER_DOCUMENT`: Executed or draft employment agreements.
- **Verification States**: `UNVERIFIED` (initial), `PENDING_REVIEW`, `VERIFIED`, `REJECTED`.

---

## 3. Storage Architecture & Safety Controls

1. **Storage Layout**:
   Files are stored on the server filesystem rooted at `data/documents/`:
   $$\text{Relative Path} = \text{users}/\{\text{userId}\}/\{\text{yyyy/MM}\}/\{\text{uuid8}\}-\{\text{sanitizedFilename}\}$$
   * Example: `users/101/2026/10/a1b2c3d4-degree_certificate.pdf`
2. **Atomic Ingestion Protocol**:
   - Step 1: Payload is written to a temporary file (`doc-write-*.tmp`).
   - Step 2: Atomic move (`StandardCopyOption.ATOMIC_MOVE`) places the file into the target directory.
   - Step 3: Database entity is persisted.
   - Step 4: If database persistence fails, the storage exception rolls back the transaction.
3. **No Direct Web Access**:
   The `data/documents` root is strictly omitted from Spring Boot static resource handlers (`/static`, `/public`). Files are accessible **only** through authenticated, authorized streaming endpoints.

