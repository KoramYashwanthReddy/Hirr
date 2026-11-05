# HirrApp Module 49 — Database & Migrations

## 1. Migration Specification

* **Migration File:** `src/main/resources/db/manual/V113_1__fair_hiring_blind_screening_and_bias_guardrails.sql`
* **Execution Status:** Validated, non-destructive, idempotent DDL (`CREATE TABLE IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`).
* **Preservation Guarantee:** Host PostgreSQL port 5432 was strictly preserved. No tables were dropped, truncated, or reset.

---

## 2. Table Schemas & Foreign Keys

### 2.1 Table: `fair_hiring_configurations`
Stores job-specific or company-default bias guardrails and masking policies.

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Unique configuration record ID. |
| `job_id` | `BIGINT` | `FK -> job_postings(id) ON DELETE CASCADE` | Optional job requisition link. |
| `company_id` | `BIGINT` | `NOT NULL, FK -> companies(id) ON DELETE CASCADE` | Multi-tenant tenant identifier. |
| `enabled` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Active status of blind screening. |
| `masked_stages` | `VARCHAR(255)` | `NOT NULL` | Comma-separated masked stages. |
| `masked_fields` | `VARCHAR(255)` | `NOT NULL` | Comma-separated masked field tokens. |
| `unmasked_roles` | `VARCHAR(255)` | `NOT NULL` | Roles authorized to bypass masking. |
| `evaluation_required_before_reveal` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Precondition requiring evaluation. |
| `reveal_permitted_stages` | `VARCHAR(255)` | `NOT NULL` | Permitted stages for unmasking. |
| `require_structured_criteria` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Mandatory criterion check. |
| `version` | `BIGINT` | `NOT NULL DEFAULT 0` | Optimistic locking token. |
| `created_by_user_id` | `BIGINT` | `NULLABLE` | Authoring user ID. |
| `updated_by_user_id` | `BIGINT` | `NULLABLE` | Modifying user ID. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Creation timestamp. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Modification timestamp. |

Indexes:
* `uq_fair_hiring_config_job` ON `(job_id) WHERE job_id IS NOT NULL`
* `idx_fair_hiring_config_comp` ON `(company_id)`

---

### 2.2 Table: `fair_hiring_reveal_events`
Immutable record of candidate unmasking actions.

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Event ID. |
| `application_id` | `BIGINT` | `NOT NULL, FK -> job_applications(id) ON DELETE CASCADE` | Target application. |
| `company_id` | `BIGINT` | `NOT NULL, FK -> companies(id) ON DELETE CASCADE` | Organization owner. |
| `revealed_by_user_id` | `BIGINT` | `NULLABLE` | User who unmasked candidate. |
| `revealed_by_email` | `VARCHAR(150)` | `NULLABLE` | Email of actor. |
| `revealed_at_stage` | `VARCHAR(50)` | `NOT NULL` | Application stage at reveal. |
| `reason` | `TEXT` | `NOT NULL` | Auditable justification. |
| `revealed_fields` | `VARCHAR(255)` | `NOT NULL DEFAULT 'ALL'` | Unmasked fields. |
| `revealed_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Action timestamp. |

Indexes:
* `idx_fair_hiring_reveal_app` ON `(application_id, revealed_at DESC)`
* `idx_fair_hiring_reveal_comp` ON `(company_id)`

---

### 2.3 Table: `fair_hiring_audit_logs`
Chronological audit entries for configuration updates, masked views, blocked resumes, and reveal rejections.

Indexes:
* `idx_fair_hiring_audit_comp` ON `(company_id, created_at DESC)`
* `idx_fair_hiring_audit_job` ON `(job_id, created_at DESC)`
* `idx_fair_hiring_audit_app` ON `(application_id, created_at DESC)`
