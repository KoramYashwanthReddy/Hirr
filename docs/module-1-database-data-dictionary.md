# Module 1: Database Data Dictionary
## HirrApp — Company Verification & Onboarding System

This dictionary catalogs all database tables, columns, data types, constraints, and relationships relevant to the Company Verification domain in HirrApp PostgreSQL.

---

### 1. `companies` (Tenant Entity)
Authoritative entity record for organizations on the platform.

| Column Name | Data Type | Nullable | Default | Constraints / References | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | No | Auto | Primary Key | Unique internal company identifier |
| `name` / `legal_name` | `VARCHAR(255)` | No | None | | Registered legal entity name |
| `trade_name` | `VARCHAR(255)` | Yes | NULL | | Public-facing trade/brand name |
| `registration_number`| `VARCHAR(100)` | Yes | NULL | UNIQUE | Official company registration number |
| `tax_id` | `VARCHAR(100)` | Yes | NULL | | Tax identification number (e.g. GSTIN/EIN/PAN) |
| `website` | `VARCHAR(255)` | Yes | NULL | | Official corporate website URL |
| `verification_status`| `VARCHAR(50)` | No | `'NOT_STARTED'` | | Status: `NOT_STARTED`, `DRAFT`, `SUBMITTED`, `UNDER_REVIEW`, `ACTION_REQUIRED`, `APPROVED`, `REJECTED`, `SUSPENDED` |
| `is_active` | `BOOLEAN` | No | `TRUE` | | Operational activity flag |
| `tier` | `VARCHAR(50)` | No | `'STANDARD'` | | Subscription tier |
| `created_at` | `TIMESTAMP` | No | `NOW()` | | Record creation timestamp |
| `updated_at` | `TIMESTAMP` | Yes | `NOW()` | | Record last update timestamp |

---

### 2. `company_members` (Tenant Membership)
Association table linking users to companies with tenant-scoped roles.

| Column Name | Data Type | Nullable | Default | Constraints / References | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | No | Auto | Primary Key | Membership identifier |
| `company_id` | `BIGINT` | No | None | FK -> `companies(id)` | Associated company tenant |
| `user_id` | `BIGINT` | No | None | FK -> `users(id)` | Associated user account |
| `role` | `VARCHAR(50)` | No | `'MEMBER'` | | Role (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`) |
| `is_primary_owner` | `BOOLEAN` | No | `FALSE` | | Designates the primary corporate legal representative |
| `status` | `VARCHAR(50)` | No | `'ACTIVE'` | | Membership status (`ACTIVE`, `INVITED`, `SUSPENDED`) |
| `created_at` | `TIMESTAMP` | No | `NOW()` | | Membership establishment date |

---

### 3. `company_verification_cases` (Verification Workflow Case)
Central lifecycle aggregate tracking a company's verification application.

| Column Name | Data Type | Nullable | Default | Constraints / References | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | No | Auto | Primary Key | Case internal identifier |
| `company_id` | `BIGINT` | No | None | FK -> `companies(id)` | Target company being verified |
| `case_reference` | `VARCHAR(64)` | No | None | UNIQUE | Human-readable case reference (e.g. `CASE-2026-0012`) |
| `status` | `VARCHAR(50)` | No | `'DRAFT'` | | Case status (`DRAFT`, `SUBMITTED`, `IN_REVIEW`, `ACTION_REQUIRED`, `APPROVED`, `REJECTED`, `SUSPENDED`) |
| `current_stage` | `VARCHAR(64)` | Yes | `'REGISTRATION'`| | Current active stage identifier |
| `completion_pct` | `INT` | No | `0` | `CHECK (completion_pct BETWEEN 0 AND 100)` | Progress percentage |
| `assigned_reviewer_id` | `BIGINT` | Yes | NULL | FK -> `users(id)` | Hirr compliance officer assigned to case |
| `submitted_at` | `TIMESTAMP` | Yes | NULL | | Formal submission timestamp |
| `reviewed_at` | `TIMESTAMP` | Yes | NULL | | Adjudication completion timestamp |
| `version` | `BIGINT` | No | `0` | | Optimistic locking version number |

---

### 4. `verification_stages` (Progressive Milestone)
Represents progress, status, and payload data for each of the 6 stages.

| Column Name | Data Type | Nullable | Default | Constraints / References | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | No | Auto | Primary Key | Stage progress identifier |
| `case_id` | `BIGINT` | No | None | FK -> `company_verification_cases(id)` | Parent verification case |
| `stage_key` | `VARCHAR(64)` | No | None | | Canonical key (`REGISTRATION`, `COMPANY_INFORMATION`, `BUSINESS_PROFILE`, `DOCUMENT_VERIFICATION`, `DOMAIN_VERIFICATION`, `FINAL_REVIEW`) |
| `status` | `VARCHAR(50)` | No | `'PENDING'` | | Stage state (`PENDING`, `IN_PROGRESS`, `SUBMITTED`, `APPROVED`, `REJECTED`, `ACTION_REQUIRED`) |
| `sequence_order` | `INT` | No | None | | Progression order (1 to 6) |
| `is_required` | `BOOLEAN` | No | `TRUE` | | Mandatory flag for case completion |
| `stage_data` | `JSONB` / `TEXT` | Yes | NULL | | Captured form payload |
| `completed_at` | `TIMESTAMP` | Yes | NULL | | Stage sign-off timestamp |

---

### 5. `verification_documents` (Statutory Evidence)
Evidence files uploaded by applicant companies.

| Column Name | Data Type | Nullable | Default | Constraints / References | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | No | Auto | Primary Key | Document metadata record ID |
| `case_id` | `BIGINT` | No | None | FK -> `company_verification_cases(id)` | Associated case |
| `document_type` | `VARCHAR(64)` | No | None | | Document type (e.g. `CERTIFICATE_OF_INCORPORATION`, `TAX_REGISTRATION`, `PROOF_OF_BUSINESS_ADDRESS`) |
| `storage_key` | `VARCHAR(255)` | No | None | UNIQUE | Cloud/local storage reference key |
| `original_filename` | `VARCHAR(255)`| No | None | | Uploaded filename |
| `file_hash_sha256` | `VARCHAR(64)` | No | None | | Cryptographic integrity hash |
| `mime_type` | `VARCHAR(100)` | No | None | | Validated content type (`application/pdf`, etc.) |
| `file_size_bytes` | `BIGINT` | No | None | | File size in bytes (max 10MB) |
| `virus_scan_status` | `VARCHAR(50)`| No | `'PENDING'` | | Scan result: `PENDING`, `CLEAN`, `INFECTED` |
| `validation_status` | `VARCHAR(50)`| No | `'PENDING'` | | Document review result: `PENDING`, `VALID`, `INVALID` |
| `uploaded_at` | `TIMESTAMP` | No | `NOW()` | | Upload timestamp |

---

### 6. `verification_reviews` (Reviewer Decisions)
Adjudications recorded by authorized Hirr reviewers.

| Column Name | Data Type | Nullable | Default | Constraints / References | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | No | Auto | Primary Key | Review record ID |
| `case_id` | `BIGINT` | No | None | FK -> `company_verification_cases(id)` | Target case |
| `reviewer_id` | `BIGINT` | No | None | FK -> `users(id)` | Adjudicating compliance officer |
| `stage_key` | `VARCHAR(64)` | Yes | NULL | | Specific stage reviewed (or NULL if full case) |
| `decision` | `VARCHAR(50)` | No | None | | `APPROVE`, `REJECT`, `REQUEST_CHANGES` |
| `internal_notes` | `TEXT` | Yes | NULL | | Confidential reviewer remarks |
| `applicant_feedback` | `TEXT` | Yes | NULL | | Customer-facing explanation |
| `created_at` | `TIMESTAMP` | No | `NOW()` | | Timestamp of decision |

---

### 7. `verification_audit_events` (Immutable Audit Trail)
Regulatory audit events for all verification activities.

| Column Name | Data Type | Nullable | Default | Constraints / References | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | No | Auto | Primary Key | Event ID |
| `case_id` | `BIGINT` | Yes | NULL | FK -> `company_verification_cases(id)` | Related case (if applicable) |
| `company_id` | `BIGINT` | No | None | FK -> `companies(id)` | Related company |
| `actor_id` | `BIGINT` | Yes | NULL | FK -> `users(id)` | User triggering the event |
| `actor_role` | `VARCHAR(50)` | Yes | NULL | | Role at time of event |
| `event_type` | `VARCHAR(100)`| No | None | | Event code (e.g. `STATUS_CHANGED`, `DOC_UPLOADED`) |
| `old_state` | `VARCHAR(100)`| Yes | NULL | | Previous state value |
| `new_state` | `VARCHAR(100)`| Yes | NULL | | New state value |
| `ip_address` | `VARCHAR(45)` | Yes | NULL | | Client IPv4/IPv6 address |
| `metadata` | `JSONB` / `TEXT` | Yes | NULL | | Structured contextual details |
| `created_at` | `TIMESTAMP` | No | `NOW()` | | Event timestamp |
