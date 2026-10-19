# Module 3 — Table and Column Data Dictionary

## Table Inventory & Detailed Specifications

---

### 1. `company_verification_cases` (Table 36)
Authoritative verification case instance governing a company's onboarding compliance lifecycle.

| Column Name | SQL Type | Constraints / Default | Description |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PRIMARY KEY, AUTO_INCREMENT | Internal primary key identifier. |
| `case_number` | VARCHAR(64) | NOT NULL, UNIQUE | Public business identifier (e.g. `CASE-2026-00001`). Safe for external references. |
| `company_id` | BIGINT | NOT NULL, FK to `companies(id)` | Authoritative company tenant identity. |
| `owner_user_id` | BIGINT | NOT NULL, FK to `users(id)` | User who initiated the verification request. |
| `workflow_version_id` | BIGINT | FK to `verification_workflow_versions(id)` | **(Module 3)** Immutable reference to governing workflow version. |
| `status` | VARCHAR(40) | NOT NULL, DEFAULT `'DRAFT'` | Status enum: `DRAFT`, `NOT_STARTED`, `IN_PROGRESS`, `SUBMITTED`, `UNDER_REVIEW`, `ACTION_REQUIRED`, `APPROVED`, `REJECTED`, `EXPIRED`, `CANCELLED`. |
| `current_stage` | VARCHAR(50) | NULL | Currently active verification stage key. |
| `decision_reason` | TEXT | NULL | **(Module 3)** Executive rationale recorded for final approval or rejection. |
| `final_decision_at`| TIMESTAMP | NULL | **(Module 3)** Timestamp when final compliance adjudication was rendered. |
| `reopened_at` | TIMESTAMP | NULL | **(Module 3)** Timestamp when case was reopened for reverification. |
| `reopened_by` | VARCHAR(100)| NULL | **(Module 3)** Email / identifier of compliance officer who reopened case. |
| `reopened_reason` | TEXT | NULL | **(Module 3)** Mandatory justification recorded when reopening workflow. |
| `notes` | TEXT | NULL | Operational case annotations. |
| `priority` | VARCHAR(20) | DEFAULT `'MEDIUM'` | Queue routing priority (`LOW`, `MEDIUM`, `HIGH`, `EXPEDITED`). |
| `rejection_reason`| TEXT | NULL | Rejection feedback provided to applicant. |
| `submitted_at` | TIMESTAMP | NULL | Initial submission timestamp. |
| `last_reviewed_at`| TIMESTAMP | NULL | Most recent reviewer activity timestamp. |
| `completed_at` | TIMESTAMP | NULL | Workflow terminal completion timestamp. |
| `version` | BIGINT | NOT NULL, DEFAULT 0 | JPA `@Version` optimistic locking counter. |
| `created_at` | TIMESTAMP | NOT NULL | Creation audit timestamp. |
| `updated_at` | TIMESTAMP | NOT NULL | Mutation audit timestamp. |

---

### 2. `verification_stages` (Table 37)
Runtime stage execution instances belonging to a verification case.

| Column Name | SQL Type | Constraints / Default | Description |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PRIMARY KEY, AUTO_INCREMENT | Internal primary key. |
| `verification_case_id` | BIGINT | NOT NULL, FK to `company_verification_cases(id)` | Parent verification case. |
| `stage_key` | VARCHAR(60) | NULL | Stable stage identifier (e.g. `COMPANY_IDENTITY`, `TAX_GST`). |
| `stage_type` | VARCHAR(50) | NOT NULL | Fallback stage type enum. |
| `stage_name` | VARCHAR(120)| NULL | Localized human-readable stage label. |
| `sequence` | INTEGER | NOT NULL | Ordered execution position in workflow pipeline. |
| `status` | VARCHAR(40) | NOT NULL, DEFAULT `'LOCKED'` | Stage status: `LOCKED`, `NOT_STARTED`, `IN_PROGRESS`, `READY_FOR_SUBMISSION`, `SUBMITTED`, `RESUBMITTED`, `UNDER_REVIEW`, `CHANGES_REQUESTED`, `ACTION_REQUIRED`, `APPROVED`, `COMPLETED`, `NOT_APPLICABLE`, `CANCELLED`. |
| `is_mandatory` | BOOLEAN | NOT NULL, DEFAULT TRUE | Indicates whether stage completion gates full approval. |
| `is_applicable`| BOOLEAN | NOT NULL, DEFAULT TRUE | Dynamic applicability flag. |
| `applicability_reason`| VARCHAR(255) | NULL | Justification for applicability determination. |
| `stage_data` | TEXT | NULL | JSON string payload of stage attributes. |
| `submitted_at` | TIMESTAMP | NULL | Stage submission timestamp. |
| `reviewed_at` | TIMESTAMP | NULL | Compliance officer review timestamp. |
| `reviewed_by_user_id`| BIGINT | FK to `users(id)` | Adjudicating compliance officer reference. |
| `review_notes` | TEXT | NULL | Remarks recorded during stage review. |
| `version` | BIGINT | NOT NULL, DEFAULT 0 | Optimistic lock counter. |
| `created_at` | TIMESTAMP | NOT NULL | Creation timestamp. |
| `updated_at` | TIMESTAMP | NOT NULL | Mutation timestamp. |

---

### 3. `verification_documents` (Table 38)
Metadata for statutory compliance documents and evidence attachments.

| Column Name | SQL Type | Constraints / Default | Description |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PRIMARY KEY, AUTO_INCREMENT | Internal primary key. |
| `verification_case_id` | BIGINT | NOT NULL, FK to `company_verification_cases(id)` | Parent verification case. |
| `verification_stage_id`| BIGINT | FK to `verification_stages(id)` | Attached stage execution instance. |
| `document_type` | VARCHAR(50) | NOT NULL | Statutory document category enum. |
| `evidence_category` | VARCHAR(60) | NULL | **(Module 3)** Logical classification (e.g. `INCORPORATION`, `TAX`, `IDENTITY`). |
| `original_file_name`| VARCHAR(255)| NOT NULL | Sanitized uploaded file name. |
| `mime_type` | VARCHAR(100)| NOT NULL | Detected media type (e.g. `application/pdf`). |
| `file_size` | BIGINT | NOT NULL | Size in bytes. |
| `checksum` | VARCHAR(64) | NULL | Cryptographic SHA-256 hash. |
| `storage_reference` | VARCHAR(500)| NULL | Safe private object storage reference URI. |
| `uploaded_by_user_id` | BIGINT | NOT NULL, FK to `users(id)` | User who uploaded evidence. |
| `status` | VARCHAR(40) | NOT NULL, DEFAULT `'SUBMITTED'` | Document review status. |
| `validation_status` | VARCHAR(40) | DEFAULT `'PENDING_SCAN'` | **(Module 3)** Technical validation: `PENDING_SCAN`, `VALID`, `MALWARE_DETECTED`, `REJECTED`. |
| `version_number` | INTEGER | NOT NULL, DEFAULT 1 | Sequential document version counter. |
| `is_archived` | BOOLEAN | NOT NULL, DEFAULT FALSE | **(Module 3)** Soft-archive indicator for superseded documents. |
| `deleted_at` | TIMESTAMP | NULL | **(Module 3)** Soft-deletion audit timestamp. |
| `uploaded_at` | TIMESTAMP | NOT NULL | Upload timestamp. |

---

### 4. `verification_reviews` (Table 39)
Compliance officer adjudications, remarks, and applicant-facing directives.

| Column Name | SQL Type | Constraints / Default | Description |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PRIMARY KEY, AUTO_INCREMENT | Internal primary key. |
| `verification_case_id` | BIGINT | NOT NULL, FK to `company_verification_cases(id)` | Parent verification case. |
| `verification_stage_id`| BIGINT | FK to `verification_stages(id)` | **(Module 3)** Adjudicated stage execution instance. |
| `reviewer_id` | BIGINT | NOT NULL, FK to `users(id)` | Authorized compliance officer. |
| `action` | VARCHAR(50) | NOT NULL | Recorded action label. |
| `decision_type` | VARCHAR(60) | NULL | **(Module 3)** Decision code (`APPROVE_STAGE`, `REQUEST_CORRECTIONS`, `REJECT_STAGE`, `APPROVE_CASE`, `REJECT_CASE`). |
| `stage_type` | VARCHAR(50) | NULL | Stage type enum. |
| `stage_key` | VARCHAR(60) | NULL | **(Module 3)** Stable stage key string. |
| `notes` | TEXT | NULL | General review remarks. |
| `internal_notes` | TEXT | NULL | **(Module 3)** Internal compliance-only deliberations (hidden from applicant). |
| `applicant_feedback` | TEXT | NULL | **(Module 3)** Official directive and instructions visible to Company Owner. |
| `reason` | TEXT | NULL | Justification for decision. |
| `associated_evidence_ids`| TEXT | NULL | **(Module 3)** Comma-separated or JSON list of reviewed document IDs. |
| `created_at` | TIMESTAMP | NOT NULL | Adjudication timestamp. |

---

### 5. `verification_audit_events` (Table 40)
Immutable append-only audit trail capturing all state transitions, actors, and justification.

| Column Name | SQL Type | Constraints / Default | Description |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PRIMARY KEY, AUTO_INCREMENT | Internal primary key. |
| `verification_case_id` | BIGINT | NOT NULL, FK to `company_verification_cases(id)` | Target verification case. |
| `verification_stage_id`| BIGINT | FK to `verification_stages(id)` | **(Module 3)** Relevant stage execution instance. |
| `actor_email` | VARCHAR(120)| NOT NULL | Authenticated user email initiating the event. |
| `actor_id` | BIGINT | NULL | **(Module 3)** User ID of actor. |
| `actor_type` | VARCHAR(40) | DEFAULT `'USER'` | **(Module 3)** Context: `USER`, `REVIEWER`, `SUPER_ADMIN`, `SYSTEM`. |
| `action` | VARCHAR(80) | NOT NULL | Transition verb (`STAGE_SUBMITTED`, `STAGE_APPROVED`, `STAGE_REOPENED`, `CASE_REOPENED`). |
| `stage` | VARCHAR(80) | NULL | Affected stage key or scope. |
| `previous_status` | VARCHAR(50) | NULL | **(Module 3)** Pre-transition status. |
| `new_status` | VARCHAR(50) | NULL | **(Module 3)** Post-transition status. |
| `reason` | TEXT | NULL | **(Module 3)** Stated reason or policy justification. |
| `details` | TEXT | NULL | Detailed operational notes. |
| `correlation_id` | VARCHAR(64) | NULL | **(Module 3)** Request correlation trace token (e.g. `REQ-a1b2c3d4`). |
| `created_at` | TIMESTAMP | NOT NULL | Immutable creation timestamp. |
