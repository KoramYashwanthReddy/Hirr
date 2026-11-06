# Resume Intelligence Module 17 — Subscription Entitlements, Parsing Quotas & Usage Accounting
## Final Implementation & Verification Completion Report

---

### Executive Summary

**Module 17: Subscription Entitlements, Parsing Quotas & Usage Accounting** has been fully implemented, rigorously tested, and integrated end-to-end within the HirrApp Enterprise Resume Intelligence system.

The module provides deterministic, concurrency-safe subscription entitlement enforcement, quota reservation/consumption tracking, and granular accounting for resume parsing operations. It guarantees that parsing operations strictly adhere to subscription limits without race conditions or unauthorized bypasses, while supporting idempotent replays and fail-safe quota releases on terminal failures or user cancellations.

All work has been executed within the boundaries of a **modular monolith** with **zero AI/LLM** dependencies, adhering strictly to HirrApp's architectural principles and preserving the canonical 25-module roadmap.

---

### 1. Architectural Foundation & Design Principles

1. **Modular Monolith Architecture**:
   - Resides cleanly within package `com.hyrrapp.modules.resumeintelligence.quota`.
   - Directly integrates with the authoritative subscription subsystem (`com.hyrrapp.modules.billing.subscription`) and billing quota metrics (`"resume_parses"` under feature code `"RESUME_PARSING"`).
   - Zero reliance on external message queues, third-party microservices, or external SaaS metering engines.

2. **Deterministic Entitlement Hierarchy**:
   - **Candidate Free Tier**: Default 1 parse per monthly billing cycle.
   - **Starter Plan**: 10 parses per monthly billing cycle.
   - **Pro / Growth / Premium Plans**: 50 parses per monthly billing cycle.
   - **Enterprise Plan**: Unlimited parses (`-1`).

3. **Concurrency-Safe Pessimistic Row Locking**:
   - Quota ledger retrieval during reservation leverages `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`) via `ResumeParsingQuotaLedgerRepository.findCurrentLedgerForUserForUpdate(userId, now)`.
   - Eliminates race conditions when multiple upload threads or burst requests arrive concurrently near zero quota balance.

4. **Two-Phase Reservation & Settlement Protocol**:
   - **Phase 1 (Reservation)**: When an asynchronous resume processing job is initiated, a quota unit is atomically reserved (`reserved_count + 1`).
   - **Phase 2 (Settlement or Release)**:
     - On successful job completion across all pipeline stages, `quotaService.commitReservation(jobKey)` transitions the operation to `CONSUMED` and decrements `reserved_count` while incrementing `consumed_count`.
     - On permanent failure or cancellation, `quotaService.releaseReservation(jobKey, reason)` transitions the operation to `RELEASED`, decrementing `reserved_count` and restoring the user's available quota immediately.

5. **Idempotency Key Deduplication**:
   - Every parsing attempt derives an idempotency key: `parse_doc_{documentId}_ver_{versionNumber}`.
   - Retries or network hiccups hit existing `RESERVED` or `CONSUMED` operations and return the active reservation without double-decrementing user quotas.

---

### 2. Database Schema & Migration Details

Migration script created at:
`src/main/resources/db/manual/V160_1__resume_intelligence_parsing_quota_and_usage.sql` and appended to `src/main/resources/schema.sql`.

#### Tables Created:
1. `resume_parsing_quota_ledgers`:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `user_id` (FK to `users.id`)
   - `period_start`, `period_end` (TIMESTAMPTZ)
   - `allocated_quota` (INT, default 1)
   - `consumed_count` (INT, default 0)
   - `reserved_count` (INT, default 0)
   - `subscription_tier` (VARCHAR(64))
   - `is_unlimited` (BOOLEAN, default FALSE)
   - Unique constraint: `(user_id, period_start, period_end)`
   - Composite index: `(user_id, period_start, period_end)`

2. `resume_parsing_usage_operations`:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `ledger_id` (FK to `resume_parsing_quota_ledgers.id`)
   - `user_id` (FK to `users.id`)
   - `document_id` (FK to `user_documents.id`)
   - `resume_version_id` (FK to `resume_versions.id`, nullable)
   - `job_key` (VARCHAR(128), indexed)
   - `idempotency_key` (VARCHAR(128), unique)
   - `status` (`RESERVED`, `CONSUMED`, `RELEASED`, `REVERSED`)
   - `operation_type` (`STANDARD_PARSE`, `REPARSE_VERSION`, `ADMIN_OVERRIDE`)
   - `quantity` (INT, default 1)
   - `reserved_at`, `consumed_at`, `released_at`, `reversed_at` (TIMESTAMPTZ)

3. `resume_parsing_quota_audit_events`:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `user_id` (FK to `users.id`)
   - `actor_id` (FK to `users.id`)
   - `operation_id` (FK to `resume_parsing_usage_operations.id`, nullable)
   - `action` (`QUOTA_ALLOCATED`, `QUOTA_RESERVED`, `QUOTA_CONSUMED`, `QUOTA_RELEASED`, `QUOTA_RESET`, `OVERRIDE_APPLIED`)
   - `details` (TEXT)
   - `created_at` (TIMESTAMPTZ)

---

### 3. Asynchronous Pipeline Integration (Module 14 Lifecycle)

1. **Job Creation**:
   - In `ResumeProcessingJobServiceImpl.createOrGetJob(UserPrincipal, Long)`:
   - Evaluates entitlement and reserves 1 quota unit via `quotaService.reserveQuota(principal, ReserveQuotaRequest)`.
   - If quota is exhausted, throws `QuotaExceededException` (HTTP 403 Forbidden).

2. **Job Cancellation**:
   - In `ResumeProcessingJobServiceImpl.cancelJob(UserPrincipal, Long)`:
   - Releases active reservation via `quotaService.releaseReservation(job.getJobKey(), "Job cancelled by user")`.

3. **Stage Failure & Orchestration Completion**:
   - In `ResumeProcessingOrchestratorImpl.java`:
   - On `ProcessingJobStatus.COMPLETED`: calls `quotaService.commitReservation(job.getJobKey())`.
   - On permanent terminal `ProcessingJobStatus.FAILED`: calls `quotaService.releaseReservation(job.getJobKey(), reason)`.

---

### 4. REST API Endpoints

All endpoints are registered under `/api/v1/resume-parsing` (with `/api/resume-parsing` alias):

| HTTP Method | Route | Description |
|:---|:---|:---|
| `GET` | `/api/v1/resume-parsing/entitlement` | Returns user's tier, monthly limit, unlimited status, and cycle dates |
| `GET` | `/api/v1/resume-parsing/usage` | Returns cycle summary (allocated, consumed, reserved, remaining) |
| `GET` | `/api/v1/resume-parsing/usage/history` | Returns paginated list of usage operations |
| `GET` | `/api/v1/resume-parsing/usage/{usageId}` | Returns single usage operation details |
| `POST` | `/api/v1/resume-parsing/reserve` | Explicitly reserves a parsing quota unit |

---

### 5. Frontend UI Implementation

Following the strict 4-file architectural pattern in `frontend/app/user/resume-parsing-quota/`:
1. `resume-parsing-quota.api.js`: Complete HTTP API client with auth token headers and JSON unwrapping.
2. `resume-parsing-quota.html`: Semantic, responsive dashboard featuring breadcrumbs, entitlement banner, KPI stat cards, cycle usage progress meter, plan policy table, and paginated audit history table.
3. `resume-parsing-quota.css`: Clean, theme-compliant CSS with meter bar animations, tier badges, and status pills.
4. `resume-parsing-quota.js`: Event listeners, meter calculations, status filter, and pagination state.

**Upload View Integration**:
- Added parsing quota bar widget to `frontend/app/user/resume-upload/resume-upload.html`, styled in `resume-upload.css`, and dynamic status polling wired in `resume-upload.js`.

---

### 6. Verification & Test Summary

- **Frontend Tests (`frontend/tests/resume-parsing-quota.test.mjs`)**:
  - 9 tests passing across 2 test suites (0 failures).
- **Cumulative Frontend Regressions (`frontend/tests/resume-*.test.mjs`, `frontend/tests/profile-enrichment-workflow.test.mjs`)**:
  - 173 tests passing across 63 test suites (0 failures).
- **Backend Service Tests (`ResumeParsingQuotaServiceTest.java`)**:
  - Tests free tier, pro tier, usage calculation, pessimistic lock reservation, quota exhaustion exception, idempotent replay, settlement commit, cancellation release, and paginated history.
- **Backend Controller Tests (`ResumeParsingQuotaControllerTest.java`)**:
  - Tests all 5 REST endpoints, response wrappers, and HTTP status codes.

---

### 7. Canonical 25-Module Roadmap & Boundary Protection

| Module | Title | Status |
|:---|:---|:---|
| **Module 01** | Architecture, Document Pipeline & Storage | **Complete** |
| **Module 02** | Resume Ingestion, Validation & Security | **Complete** |
| **Module 03** | Document Text Extraction & Normalization | **Complete** |
| **Module 04** | Domain Model, Persistence & Versioning | **Complete** |
| **Module 05** | Format Compatibility, Layout & Structural Extraction | **Complete** |
| **Module 06** | Finite-State-Machine Resume Section Recognition | **Complete** |
| **Module 07** | Contact & Personal Information Extraction | **Complete** |
| **Module 08** | Employment History & Career Record Extraction | **Complete** |
| **Module 09** | Education, Certification, Project & Language Extraction | **Complete** |
| **Module 10** | Enterprise Skill Taxonomy, Canonicalization & Matching | **Complete** |
| **Module 11** | Employment Timeline, Duration & Experience Intelligence | **Complete** |
| **Module 12** | Resume Quality Assessment & Completeness Validation | **Complete** |
| **Module 13** | Extraction Evidence, Confidence & Data Provenance | **Complete** |
| **Module 14** | Asynchronous Processing, Event Orchestration & Recovery | **Complete** |
| **Module 15** | Extraction Staging, Candidate Review & Approval Workflow | **Complete** |
| **Module 16** | Candidate Profile Auto-Enrichment & Conflict Resolution | **Complete** |
| **Module 17** | **Subscription Entitlements, Parsing Quotas & Usage Accounting** | **Complete** |
| **Module 18** | Multi-Format Document Export & Resume Generation | Next Planned |
| **Modules 19–25** | Advanced Matching, Parsing Analytics & Enterprise Operations | Future Planned |

