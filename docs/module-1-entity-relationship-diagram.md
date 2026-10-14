# Module 1: Entity Relationship Diagram (ERD)
## HirrApp — Company Verification & Onboarding System

This document describes the relational model governing Company Verification and related domains in PostgreSQL.

---

### 1. Mermaid Entity-Relationship Diagram

```mermaid
erDiagram
    COMPANIES ||--o{ COMPANY_MEMBERS : "has members"
    COMPANIES ||--o{ COMPANY_VERIFICATION_CASES : "submits cases"
    COMPANIES ||--o{ COMPANY_VERIFICATIONS : "historical verification"
    USERS ||--o{ COMPANY_MEMBERS : "belongs to"
    USERS ||--o{ VERIFICATION_REVIEWS : "performs review"
    USERS ||--o{ VERIFICATION_AUDIT_EVENTS : "triggers actions"

    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_STAGES : "contains stages"
    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_DOCUMENTS : "includes evidence"
    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_REVIEWS : "reviewed by"
    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_AUDIT_EVENTS : "audited by"
    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_CHANGE_REQUESTS : "clarifications"

    COMPANIES {
        bigint id PK
        varchar legal_name
        varchar trade_name
        varchar registration_number
        varchar tax_id
        varchar verification_status
        boolean is_active
        varchar tier
        timestamp created_at
        timestamp updated_at
    }

    COMPANY_MEMBERS {
        bigint id PK
        bigint company_id FK
        bigint user_id FK
        varchar role
        boolean is_primary_owner
        varchar status
        timestamp created_at
    }

    USERS {
        bigint id PK
        varchar email
        varchar full_name
        varchar role
        boolean is_active
    }

    COMPANY_VERIFICATION_CASES {
        bigint id PK
        bigint company_id FK
        varchar case_reference
        varchar status
        varchar current_stage
        integer completion_pct
        bigint assigned_reviewer_id FK
        timestamp submitted_at
        timestamp reviewed_at
        bigint version
    }

    VERIFICATION_STAGES {
        bigint id PK
        bigint case_id FK
        varchar stage_key
        varchar status
        integer sequence_order
        boolean is_required
        jsonb stage_data
        timestamp completed_at
    }

    VERIFICATION_DOCUMENTS {
        bigint id PK
        bigint case_id FK
        varchar document_type
        varchar storage_key
        varchar original_filename
        varchar file_hash_sha256
        varchar mime_type
        bigint file_size_bytes
        varchar virus_scan_status
        varchar validation_status
        timestamp uploaded_at
    }

    VERIFICATION_REVIEWS {
        bigint id PK
        bigint case_id FK
        bigint reviewer_id FK
        varchar stage_key
        varchar decision
        text internal_notes
        text applicant_feedback
        timestamp created_at
    }

    VERIFICATION_CHANGE_REQUESTS {
        bigint id PK
        bigint case_id FK
        varchar stage_key
        text request_notes
        varchar status
        text company_response
        timestamp resolved_at
    }

    VERIFICATION_AUDIT_EVENTS {
        bigint id PK
        bigint case_id FK
        bigint company_id FK
        bigint actor_id FK
        varchar actor_role
        varchar event_type
        varchar old_state
        varchar new_state
        varchar ip_address
        jsonb metadata
        timestamp created_at
    }
```

---

### 2. Referential Integrity & Foreign Key Strategy
- **`company_members -> companies`**: `ON DELETE CASCADE`. If a company is expunged, tenant membership records are cleaned up.
- **`company_verification_cases -> companies`**: `ON DELETE RESTRICT`. A company cannot be deleted if active or historical compliance records exist.
- **`verification_stages -> company_verification_cases`**: `ON DELETE CASCADE`. Stages are subordinate to the parent case.
- **`verification_documents -> company_verification_cases`**: `ON DELETE RESTRICT`. Evidence documents must be retained for compliance audits.
- **`verification_reviews -> users`**: `ON DELETE RESTRICT`. Reviewer signatures cannot be deleted if the reviewer user account is deactivated.
- **`verification_audit_events -> company_verification_cases`**: `ON DELETE RESTRICT`. Audit events are immutable legal records.
