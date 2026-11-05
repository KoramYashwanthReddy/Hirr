# HirrApp — Module 03 Deliverable B: Database & Migration Audit

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 03 — Non-Destructive Repository, Database & Migration Audit
- **Deliverable:** Deliverable B — Database Schema & Migration Audit
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Audit Date:** October 2026
- **Auditor Role:** Principal Software Architect, PostgreSQL Database Architect
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This audit examines the PostgreSQL database schema and migration scripts governing the recruitment lifecycle in HirrApp. The database utilizes PostgreSQL 16 (on port 5432 in production/dev, and port 5433 in microservices containers). Schema evolution is tracked under `src/main/resources/db/manual/` alongside `src/main/resources/schema.sql`.

Key findings:
1. Core recruitment tables (`job_applications`, `recruitment_stages`, `candidate_evaluations`, `job_application_submission_ledger`, `job_screening_criteria`, `hiring_decisions`, `interviews`, `interview_evaluations`, `recruitment_task_assignments`) are well-indexed and maintain appropriate foreign key constraints.
2. **Critical Schema Gap**: The `job_offers` entity and database table are completely absent from the schema despite `ApplicationStatus.OFFER` being a recognized lifecycle state in Java.
3. **Redundancy**: Dual evaluation mechanisms exist (`candidate_evaluations` in the application package vs `interview_evaluations` in the interview package) requiring unified scoring normalization in subsequent modules.

---

## 2. Migration Strategy & Directory Analysis

### 2.1 Migration Directory & Versioning Strategy
- **Location:** `src/main/resources/db/manual/`
- **Pattern:** `V{version}_{minor}__{description}.sql` (e.g., `V68_1__job_application_lifecycle_enhancements.sql`)
- **Execution Mechanism:** Currently managed via script runner and Flyway compatibility standards.
- **Safety Directive:** Strict forward-only migrations. No destructive `DROP TABLE`, `DROP COLUMN`, or `TRUNCATE` operations are permitted. All adjustments must use additive `ADD COLUMN IF NOT EXISTS` and non-locking index creation.

### 2.2 Audit of Key Recruitment Migration Scripts

#### A. `V68_1__job_application_lifecycle_enhancements.sql`
- **Scope:** Enhances `job_applications` with tenant links, dynamic form answers, withdrawal tracking, and rejection reasons.
- **Added Columns:** `job_id`, `company_id`, `form_version_id`, `form_answers_json`, `withdrawn_at`, `rejection_reason`, `version` (optimistic locking).
- **Constraints & Indexes:**
  - Foreign key `fk_job_applications_job` referencing `job_postings(id) ON DELETE SET NULL`.
  - Foreign key `fk_job_applications_company` referencing `companies(id) ON DELETE CASCADE`.
  - Unique constraint/index preventing duplicate active applications per user/job.
- **Audit Finding:** COMPLIANT. Successfully enforces multi-tenancy (`company_id`) and prevents data loss (`ON DELETE SET NULL` on job postings).

#### B. `V69_1__recruitment_pipeline_workflow.sql`
- **Scope:** Creates `recruitment_stages`, adds recruiter assignments to `job_applications`, and initializes candidate evaluation history.
- **Tables Created / Altered:**
  - `recruitment_stages`: Configurable pipeline stages supporting platform defaults (`company_id IS NULL`) and company overrides.
  - `job_applications`: Adds `assigned_recruiter_id`, `assigned_at`, `assigned_by_user_id`.
- **Indexes:** `idx_recruitment_stages_company`, `idx_recruitment_stages_job`, `idx_recruitment_stages_code`.
- **Audit Finding:** COMPLIANT. Flexible hierarchical stage design allows system defaults with optional company customizations.

#### C. `V74_1__cumulative_job_application_submission_ledger.sql`
- **Scope:** Idempotent application submission ledger.
- **Table Created:** `job_application_submission_ledger`.
- **Key Columns:** `idempotency_key`, `user_id`, `job_id`, `submission_hash`, `status`, `response_payload_json`, `created_at`.
- **Audit Finding:** EXCELLENT. Protects against duplicate concurrent submissions and network retries.

#### D. `V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql`
- **Scope:** Advanced collaborative scoring, screening criteria rubrics, hiring decisions, and recruitment task tracking.
- **Tables Created:**
  - `job_screening_criteria` & `job_screening_criterion_items`
  - `hiring_decisions` (stores formal approval consensus, recommendation, reasons, and sign-offs)
  - `recruitment_task_assignments` (tracks internal hiring team tasks)
- **Audit Finding:** COMPLIANT. Enterprise-grade collaborative decision persistence.

---

## 3. Comprehensive Table-by-Table Schema Inspection

### 3.1 `job_applications`
- **Primary Key:** `id` (BIGSERIAL / BIGINT)
- **Tenant Key:** `company_id` (BIGINT)
- **Foreign Keys:**
  - `user_id` -> `users(id)`
  - `job_id` -> `job_postings(id)`
  - `company_id` -> `companies(id)`
  - `current_stage_id` -> `recruitment_stages(id)`
- **Auditing & Concurrency:** `created_at`, `updated_at`, `version` (optimistic locking)
- **Status Column:** `status` (VARCHAR(50)) mapping to `ApplicationStatus` enum.
- **Audit Observation:** Well-modeled. Optimistic locking prevents lost updates during concurrent recruiter evaluations.

### 3.2 `recruitment_stages`
- **Primary Key:** `id` (BIGSERIAL)
- **Columns:** `company_id`, `job_id`, `stage_code`, `stage_name`, `display_order`, `is_active`, `is_terminal`, `color_code`.
- **Audit Observation:** Clean stage model. `display_order` enables drag-and-drop pipeline reordering.

### 3.3 `candidate_evaluations`
- **Primary Key:** `id` (BIGSERIAL)
- **Foreign Keys:** `application_id` -> `job_applications(id)`, `evaluator_id` -> `users(id)`.
- **Columns:** `score` (INTEGER), `recommendation` (VARCHAR(50)), `strengths`, `weaknesses`, `notes`.
- **Audit Observation:** Used by recruiters and managers. Duplicates some fields found in `interview_evaluations`.

### 3.4 `interviews`
- **Primary Key:** `id` (BIGSERIAL)
- **Foreign Keys:** `application_id` -> `job_applications(id)`, `candidate_id` -> `users(id)`.
- **Columns:** `title`, `scheduled_start`, `scheduled_end`, `status` (`SCHEDULED`, `COMPLETED`, `CANCELLED`), `meeting_link`, `location`.
- **Audit Observation:** Solid core entity, but currently lacks direct `company_id` column (relies on traversal through `job_applications`), which makes tenant-filtered queries slower.

### 3.5 `interview_evaluations`
- **Primary Key:** `id` (BIGSERIAL)
- **Foreign Keys:** `interview_id` -> `interviews(id)`, `interviewer_id` -> `users(id)`.
- **Columns:** `overall_rating` (INTEGER), `technical_score`, `cultural_score`, `feedback_text`, `submitted_at`.
- **Audit Observation:** Clean round-specific feedback table.

### 3.6 `hiring_decisions`
- **Primary Key:** `id` (BIGSERIAL)
- **Foreign Keys:** `application_id` -> `job_applications(id)`, `decided_by_user_id` -> `users(id)`.
- **Columns:** `decision` (`HIRE`, `REJECT`, `HOLD`), `notes`, `approved_at`, `compensation_approved`.
- **Audit Observation:** Essential for multi-step approval workflow.

### 3.7 `job_screening_criteria`
- **Primary Key:** `id` (BIGSERIAL)
- **Foreign Keys:** `job_id` -> `job_postings(id)`, `company_id` -> `companies(id)`.
- **Columns:** `version`, `title`, `minimum_passing_score`, `is_weighted`, `is_active`.
- **Audit Observation:** Allows customizable pre-screening before human review.

### 3.8 `job_application_submission_ledger`
- **Primary Key:** `id` (BIGSERIAL)
- **Unique Constraint:** `uk_jasl_idempotency_key` (`idempotency_key`).
- **Columns:** `user_id`, `job_id`, `submission_hash`, `status`, `response_payload_json`.
- **Audit Observation:** Flawless idempotency implementation.

### 3.9 The Missing `job_offers` Entity & Schema Analysis
- **Current State:** **MISSING FROM SCHEMA**.
- **Evidence:** `ApplicationStatus.OFFER` exists in `com.hyrrapp.modules.application.entity.ApplicationStatus`, but no corresponding `JobOffer` entity or `job_offers` table exists in PostgreSQL.
- **Architectural Risk:** HIGH. Attempting to manage formal offers, candidate counter-proposals, compensation packages, offer expiration timers, or document signatures without an offer entity forces unstructured data into `job_applications.notes` or arbitrary status changes.
- **Remediation:** Introduce `job_offers` and `job_offer_events` tables in Module 04 / Module 34 via forward migration.

---

## 4. Summary Table 16.2: Database & Migration Audit Summary

| Entity / Table | Migration File | Audit Status | Primary Keys & Foreign Keys | Indexes & Constraints | Schema Gaps / Drift | Risk Level | Remediation Action |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `job_applications` | `V68_1`, `V69_1` | COMPLIANT | PK: `id`<br>FK: `job_id`, `company_id`, `user_id` | Unique(`user_id`, `job_id`, active), `idx_app_company` | None. Contains version locking. | LOW | Maintain forward-only compatibility. |
| `recruitment_stages` | `V69_1` | COMPLIANT | PK: `id`<br>FK: `company_id`, `job_id` | `idx_stages_company`, `idx_stages_job` | None. Supports system defaults. | LOW | Reuse existing entity. |
| `candidate_evaluations` | `V69_1` | COMPLIANT | PK: `id`<br>FK: `application_id`, `evaluator_id` | `idx_eval_application` | Duplicates fields in `interview_evaluations`. | MEDIUM | Normalize evaluation contracts in Module 27. |
| `job_application_submission_ledger` | `V74_1` | COMPLIANT | PK: `id` | Unique(`idempotency_key`), `idx_ledger_user_job` | None. | LOW | Retain as golden idempotency ledger. |
| `job_screening_criteria` | `V88_1` | COMPLIANT | PK: `id`<br>FK: `job_id`, `company_id` | Unique(`job_id`, `version`), `idx_jsc_company` | None. Rubric item table also present. | LOW | Full compatibility verified. |
| `hiring_decisions` | `V88_1` | COMPLIANT | PK: `id`<br>FK: `application_id`, `decided_by` | `idx_hiring_decisions_app` | Missing multi-signer approval chain. | MEDIUM | Extend in Module 31 for executive signoffs. |
| `interviews` | Base DDL | COMPLIANT | PK: `id`<br>FK: `application_id`, `candidate_id` | `idx_interviews_app`, `idx_interviews_date` | Lacks direct `company_id` denormalization. | MEDIUM | Add `company_id` column to avoid deep join. |
| `interview_evaluations` | Base DDL | COMPLIANT | PK: `id`<br>FK: `interview_id`, `interviewer_id` | `idx_ie_interview` | Scorecard rubric JSON not yet structured. | MEDIUM | Add structured scorecard rubric in Module 28. |
| `recruitment_task_assignments` | `V88_1` | COMPLIANT | PK: `id`<br>FK: `application_id`, `assignee_id` | `idx_rta_assignee`, `idx_rta_app` | None. | LOW | Standard task tracking. |
| `job_offers` *(MISSING)* | NONE | **MISSING** | Target: PK `id`, FK `application_id`, `company_id` | Target: Unique active offer per application | Table and Entity completely absent from codebase. | **HIGH** | Create `V91_1__job_offers_and_contracts.sql` in Module 04. |
| `pre_hire_verifications` *(MISSING)* | NONE | **MISSING** | Target: PK `id`, FK `application_id`, `user_id` | Target: `idx_phv_application` | Verification entity and table absent. | MEDIUM | Create in Module 36 (Pre-Hire Verification). |

---

## 5. Forward-Only Migration Blueprint
To preserve PostgreSQL integrity and maintain zero-downtime compatibility:
1. All future migrations must begin at `V91_1` or higher.
2. Tables must include `created_at`, `updated_at`, and `version` columns.
3. Every recruitment table must include a non-nullable or foreign-keyed `company_id` to guarantee tenant isolation.
4. Never alter existing column types; introduce new columns with safe default values.
