# Module 3 — Entity Relationship Diagram (ERD)

## Visual Entity-Relationship Diagram

```mermaid
erDiagram
    COMPANIES ||--o{ COMPANY_MEMBERS : has
    USERS ||--o{ COMPANY_MEMBERS : binds
    COMPANIES ||--o{ COMPANY_VERIFICATION_CASES : owns
    USERS ||--o{ COMPANY_VERIFICATION_CASES : creates

    VERIFICATION_WORKFLOW_DEFINITIONS ||--o{ VERIFICATION_WORKFLOW_VERSIONS : releases
    VERIFICATION_WORKFLOW_VERSIONS ||--o{ VERIFICATION_WORKFLOW_STAGE_DEFINITIONS : contains
    VERIFICATION_WORKFLOW_VERSIONS ||--o{ COMPANY_VERIFICATION_CASES : governs

    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_STAGES : executes
    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_DOCUMENTS : attaches
    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_REVIEWS : records
    COMPANY_VERIFICATION_CASES ||--o{ VERIFICATION_AUDIT_EVENTS : tracks

    VERIFICATION_STAGES ||--o{ VERIFICATION_DOCUMENTS : satisfies
    VERIFICATION_STAGES ||--o{ VERIFICATION_REVIEWS : adjudicates
    VERIFICATION_STAGES ||--o{ VERIFICATION_AUDIT_EVENTS : logs

    COMPANIES {
        bigint id PK
        varchar name
        varchar domain
        varchar status
        varchar verification_status
        timestamp created_at
    }

    COMPANY_MEMBERS {
        bigint id PK
        bigint company_id FK
        bigint user_id FK
        varchar role
        boolean is_active
    }

    VERIFICATION_WORKFLOW_DEFINITIONS {
        bigint id PK
        varchar workflow_key UK
        varchar name
        text description
        integer active_version
        varchar status
    }

    VERIFICATION_WORKFLOW_VERSIONS {
        bigint id PK
        bigint workflow_definition_id FK
        integer version_number
        varchar status
        timestamp published_at
        text change_summary
    }

    COMPANY_VERIFICATION_CASES {
        bigint id PK
        varchar case_number UK
        bigint company_id FK
        bigint owner_user_id FK
        bigint workflow_version_id FK
        varchar status
        varchar current_stage
        text decision_reason
        timestamp final_decision_at
        timestamp reopened_at
        varchar reopened_by
        text reopened_reason
        bigint version "Optimistic Lock"
        timestamp submitted_at
        timestamp completed_at
    }

    VERIFICATION_STAGES {
        bigint id PK
        bigint verification_case_id FK
        varchar stage_key
        varchar stage_type
        varchar stage_name
        integer sequence
        varchar status
        boolean is_mandatory
        boolean is_applicable
        text stage_data
        timestamp submitted_at
        timestamp reviewed_at
        bigint reviewed_by_user_id FK
        text review_notes
    }

    VERIFICATION_DOCUMENTS {
        bigint id PK
        bigint verification_case_id FK
        bigint verification_stage_id FK
        varchar document_type
        varchar evidence_category
        varchar storage_reference
        varchar original_file_name
        varchar mime_type
        bigint file_size
        varchar checksum
        varchar validation_status
        varchar status
        boolean is_archived
        timestamp uploaded_at
    }

    VERIFICATION_REVIEWS {
        bigint id PK
        bigint verification_case_id FK
        bigint verification_stage_id FK
        bigint reviewer_id FK
        varchar action
        varchar decision_type
        varchar stage_type
        varchar stage_key
        text internal_notes
        text applicant_feedback
        text reason
        timestamp created_at
    }

    VERIFICATION_AUDIT_EVENTS {
        bigint id PK
        bigint verification_case_id FK
        bigint verification_stage_id FK
        bigint actor_id
        varchar actor_email
        varchar actor_type
        varchar action
        varchar stage
        varchar previous_status
        varchar new_status
        varchar correlation_id
        text reason
        text details
        timestamp created_at
    }
```

---

## Relationship Cardinalities & Rules

1. **`COMPANIES` to `COMPANY_VERIFICATION_CASES`**: One-to-Many (`1:N`). Enforced by business logic and unique active case index (`idx_verif_cases_comp_status`) so a company cannot hold duplicate inflight active cases.
2. **`VERIFICATION_WORKFLOW_VERSIONS` to `COMPANY_VERIFICATION_CASES`**: One-to-Many (`1:N`). Many verification cases can be governed by a published workflow version. The version link is immutable for historical audit fidelity.
3. **`COMPANY_VERIFICATION_CASES` to `VERIFICATION_STAGES`**: One-to-Many (`1:N`). Each case has an ordered set of stage execution records instantiated from the governing workflow version stage definitions.
4. **`VERIFICATION_STAGES` to `VERIFICATION_DOCUMENTS`**: One-to-Many (`1:N`). Statutory documents are attached both to the verification case and to the specific stage execution instance that required them.
5. **`VERIFICATION_STAGES` to `VERIFICATION_REVIEWS`**: One-to-Many (`1:N`). A stage may undergo review iterations (e.g. `REQUEST_CORRECTIONS` followed by `APPROVE_STAGE`).
6. **`COMPANY_VERIFICATION_CASES` to `VERIFICATION_AUDIT_EVENTS`**: One-to-Many (`1:N`). Complete chronological history of state transitions, actor emails, request correlation IDs, and rationale.
