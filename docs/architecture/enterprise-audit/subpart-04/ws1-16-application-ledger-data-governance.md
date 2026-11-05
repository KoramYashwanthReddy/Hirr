# WS1.16 — Application Ledger Data Governance, Retention, Erasure, and Idempotency Policy

**Executive Audit & Governance Register**  
**Role:** Principal Backend Architect, Data Governance Engineer, PostgreSQL Specialist, and Application Security Engineer  
**Date:** 2026-10-23  
**Status:** COMPLETE (Governance Register Established; Unapproved Proposals Formally Rejected/Pending; Zero Host DB Access)  
**Readiness Gate:** Module 06 remains STRICT NO-GO (Gates 1, 2, 3, 6, 7, 10 remain Open/Blocked)

---

## 1. Executive Summary & Audit Context

Following workstreams WS1.14 and WS1.15, the cumulative job application submission ledger (`V74_1__cumulative_job_application_submission_ledger.sql`), the 9-method PostgreSQL ledger test suite (`JobApplicationLedgerPostgresIntegrationTest`), and the dedicated CI workflow (`.github/workflows/postgres-verification.yml`) were successfully implemented.

However, prior enterprise audits identified critical unresolved data governance questions:
1. Does the durable submission ledger retain identifying candidate data indefinitely?
2. How does the ledger interact with user account deletion (`purgeUser`) and GDPR/CCPA erasure rights?
3. What is the contract when an idempotency key expires from the 24-hour API cache (`api_idempotency_records`)?
4. Why do key scoping rules diverge between the outer API cache (actor + operation + key) and the inner ledger (job + applicant + key hash)?
5. Does the previously floated "30-day retention period" have legal or product authorization?

**WS1.16 delivers a rigorous, evidence-based data governance audit.** Concrete source code, database constraints, entity lifecycle events, and purge queries were examined across `JobApplicationServiceImpl`, `IdempotencyService`, `UserServiceImpl`, and `SuperAdminServiceImpl`.

**Key Finding:** The previously proposed 30-day retention rule was an informal proposal that has **NEVER received product, architectural, or legal approval**. It is formally marked **UNAPPROVED / REJECTED** in this register. Decisions requiring executive signoff are cataloged with rigorous impact analyses and left **PENDING APPROVAL**, ensuring no unapproved destructive cleanup or legal assumptions are committed.

---

## 2. Actual Codebase Implementation & Architecture

HirrApp operates a **two-tier idempotency hierarchy**:

```mermaid
flowchart TD
    Client["Client POST /api/applications/apply/{jobId} (Header: Idempotency-Key)"] --> Controller["JobApplicationController"]
    
    subgraph Tier1 ["Tier 1: Outer API Response Cache (IdempotencyService)"]
        Controller --> CheckTier1{"startOrCheckOperation()<br/>Key: (idempotency_key, 'JOB_APPLICATION_SUBMISSION', actor_email)"}
        CheckTier1 -- "Cache Hit & Valid (TTL < 24h)" --> ReplayTier1["Return Cached Response Snapshot immediately (Status 201)"]
        CheckTier1 -- "Conflict (Same Key, Different Payload)" --> ConflictTier1["Throw 409 IdempotencyConflictException"]
        CheckTier1 -- "Miss / Expired (TTL >= 24h)" --> LockJob["Acquire Row Lock: job_postings SELECT ... FOR UPDATE"]
    end

    subgraph Tier2 ["Tier 2: Inner Durable Ledger (JobApplicationServiceImpl)"]
        LockJob --> CheckTier2{"replaySubmission()<br/>Key: (job_id, applicant_user_id, SHA256(key))"}
        CheckTier2 -- "Ledger Hit & Hash Matches" --> FetchApp["Reconstruct current JobApplication from repository"]
        FetchApp -- "Application Found" --> ReplayTier2["Return Replayed JobApplicationResponse (No count increment)"]
        FetchApp -- "Application Hard-Deleted" --> NotFoundTier2["Throw 404 ResourceNotFoundException"]
        CheckTier2 -- "Ledger Hit & Hash Differs" --> ConflictTier2["Throw 409 IdempotencyConflictException"]
        CheckTier2 -- "Ledger Miss" --> CreateApp["Execute Submission, Increment Counter, Write Ledger Row (Single @Transactional)"]
    end
```

### Concrete Architectural Findings:
1. **Tier 1 (Outer / API Cache Layer):**
   - **Entity/Table:** `ApiIdempotencyRecord` / `api_idempotency_records`.
   - **Scope:** `(idempotency_key, operation_type, actor_email)`.
   - **Data Stored:** HTTP status code, `response_payload` (full serialized JSON of `JobApplicationResponse`), `request_hash`, `resource_id`.
   - **Lifecycle:** `PENDING` -> `COMPLETED` / `FAILED`.
   - **TTL & Expiry:** Hardcoded 24-hour expiration (`expires_at = now.plusHours(24)`).
   - **Cleanup:** Hourly background task `@Scheduled cleanupExpiredRecords()` deletes all rows where `expires_at <= now()`.
2. **Tier 2 (Inner / Durable Submission Ledger Layer):**
   - **Entity/Table:** `JobApplicationSubmissionLedger` / `job_application_submission_ledger`.
   - **Scope:** `(job_id, applicant_user_id, idempotency_key_hash)`.
   - **Data Stored:** Scalar IDs (`job_id`, `application_id`, `applicant_user_id`), cryptographic hashes (`idempotency_key_hash`, `request_hash`), `record_type = 'SUBMISSION'`, `submission_count = 1L`, `submitted_at`.
   - **Data Minimization:** **Zero raw personal text** (no cover letter, notes, or form answers) is stored in the ledger.
   - **Absence of Foreign Keys:** The table intentionally declares no foreign keys to `job_postings`, `job_applications`, or `users`. This allows the ledger record to survive entity deletions and guarantee cumulative submission count integrity.
   - **No Expiration / Cleanup:** Ledger records are stored indefinitely. No cleanup task exists.

---

## 3. Governance Decision Register

### Decision A — Submission Ledger Data Retention

| Field | Detail |
|---|---|
| **Decision ID** | **DEC-GOV-01** |
| **Business Question** | How long should individual rows in `job_application_submission_ledger` be retained? |
| **Current Implementation** | Retained indefinitely (`TIMESTAMP` column `submitted_at`; no TTL or cleanup job). |
| **Policy Options** | **Option A1 (Permanent Retained History):** Keep all ledger rows indefinitely.<br/>**Option A2 (Tiered Retention with Baseline Aggregation):** Retain row-level detail for an approved operational window (e.g. 180 or 365 days) for deduplication; subsequently aggregate expired records into a `RECORD_TYPE = 'BASELINE'` summary row per job and prune linkable IDs.<br/>**Option A3 (Proposed 30-Day Window):** Delete individual rows after 30 days without aggregation. |
| **Security & Privacy Implications** | Option A1 accumulates pseudo-identifiers (`applicant_user_id`, `application_id`) over years. Option A2 satisfies data minimization (GDPR Art. 5(1)(c)). Option A3 causes premature deduplication loss. |
| **Data Integrity Implications** | Option A1 guarantees lifetime deduplication per user. Option A2 preserves cumulative `applications_count` exactly while bounding index size. Option A3 risks counter drift if deleted rows cannot be audited. |
| **Required Approver** | Product Owner, Enterprise Data Architect, and Data Privacy Officer (DPO). |
| **Approval Status** | **PENDING APPROVAL** (Option A3 formally **REJECTED**; Option A2 recommended for review). |
| **Implementation Consequences** | If Option A2 is approved: Requires an additive migration adding aggregation stored procedure or scheduled Spring batch job, with verification that `applications_count` remains unaffected. |

---

### Decision B — Account Erasure & GDPR Right to be Forgotten

| Field | Detail |
|---|---|
| **Decision ID** | **DEC-GOV-02** |
| **Business Question** | When a user account is purged (`purgeUser`), how must `job_application_submission_ledger` and `api_idempotency_records` be processed? |
| **Current Implementation** | `UserServiceImpl.purgeUserNative` and `SuperAdminServiceImpl.purgeUserNative` previously deleted `job_applications` and `users`, but left linkable `applicant_user_id` in the ledger and personal response payloads in `api_idempotency_records`. In WS1.16, `api_idempotency_records` was wired into `purgeUserNative`. |
| **Policy Options** | **Option B1 (Anonymize Ledger + Immediate Cache Purge):** In `purgeUserNative`, immediately execute `DELETE FROM api_idempotency_records WHERE LOWER(actor_email) = :email;` AND `UPDATE job_application_submission_ledger SET applicant_user_id = NULL, application_id = NULL, request_hash = NULL WHERE applicant_user_id = :id;`.<br/>**Option B2 (Delete Ledger Rows):** Execute `DELETE FROM job_application_submission_ledger WHERE applicant_user_id = :id;`.<br/>**Option B3 (Lawful Exemption Retention):** Retain raw IDs under documented accounting/fraud exemption. |
| **Security & Privacy Implications** | Option B1 severs all linkable personal identifiers, satisfying GDPR Art. 17 right to erasure. Option B2 violates accounting requirements. Option B3 requires formal legal justification. |
| **Data Integrity Implications** | Option B1 preserves cumulative `submission_count` and counter integrity. Since `uk_job_app_submission_idempotency` includes `applicant_user_id`, setting it to `NULL` terminates replay protection for the purged user (safe, as user no longer exists). Option B2 corrupts cumulative job counts. |
| **Required Approver** | Legal/Compliance Counsel and Lead Application Architect. |
| **Approval Status** | **RECOMMENDED: Option B1**. Cache purge implemented in WS1.16; ledger column nullification **PENDING APPROVAL**. |
| **Implementation Consequences** | Cache purge is live. Ledger anonymization query ready for inclusion in `purgeUserNative` upon legal approval. |

---

### Decision C — Replay Behavior After Expiration

| Field | Detail |
|---|---|
| **Decision ID** | **DEC-GOV-03** |
| **Business Question** | What happens when an idempotency key is submitted after the 24-hour outer API cache has expired? |
| **Current Implementation** | Tier 1 misses or resets. Tier 2 (`job_application_submission_ledger`) intercepts the request: if payload matches, reconstructs current application from database; if application was deleted, returns 404; if payload differs, throws 409 Conflict. **Zero duplicate applications or counter increments occur.** |
| **Policy Options** | **Option C1 (Two-Tier Hierarchy - Status Quo):** 24-hour fast response cache + permanent ledger deduplication.<br/>**Option C2 (Permanent Snapshot Storage):** Store immutable response JSON in ledger.<br/>**Option C3 (Key Expiry Permits New Submission):** Expired key permits fresh application. |
| **Security & Privacy Implications** | Option C1 minimizes stored response PII to 24 hours. Option C2 stores candidate PII permanently in ledger (violates data minimization). Option C3 allows accidental double-submissions. |
| **Data Integrity Implications** | Option C1 guarantees cumulative counter immutability and same-job duplicate prevention. |
| **Required Approver** | Lead API Architect and Product Owner. |
| **Approval Status** | **APPROVED ARCHITECTURE (Option C1)**. Already implemented in code; documented as standard contract. |
| **Implementation Consequences** | None; existing implementation conforms to Option C1. |

---

### Decision D — Idempotency-Key Scope Alignment

| Field | Detail |
|---|---|
| **Decision ID** | **DEC-GOV-04** |
| **Business Question** | Why is Tier 1 scoped globally to actor+operation while Tier 2 is scoped per job+applicant? |
| **Current Implementation** | Tier 1 unique index: `(idempotency_key, operation_type, actor_email)`. Tier 2 unique index: `(job_id, applicant_user_id, idempotency_key_hash)`.<br/>*Consequence:* Reusing key `K` across different jobs fails with 409 within 24 hours (due to payload hash mismatch), but succeeds after 24 hours. |
| **Policy Options** | **Option D1 (Align Tier 1 to Job Scope):** Modify Tier 1 to include `tenant_id` or job identifier in uniqueness.<br/>**Option D2 (Maintain Actor-Operation Scope):** Document that within 24 hours, an HTTP Idempotency-Key is an execution transaction ID unique to the caller. |
| **Security & Privacy Implications** | Option D2 prevents key collision attacks across different operations by the same actor. |
| **Data Integrity Implications** | Option D2 enforces strict client discipline: clients should generate a unique UUID per submission attempt. |
| **Required Approver** | API Governance Board. |
| **Approval Status** | **PENDING APPROVAL** (Option D2 recommended for backward compatibility). |
| **Implementation Consequences** | If Option D2 is confirmed: Document client guidance in API contract documentation. |

---

### Decision E — Payload Integrity & Hashing Canonicalization

| Field | Detail |
|---|---|
| **Decision ID** | **DEC-GOV-05** |
| **Business Question** | How is payload integrity validated, and how are false 409 conflicts avoided? |
| **Current Implementation** | Tier 1 hashes JSON map of `(jobId, request)`; Tier 2 hashes `jobId + ":" + JSON(request)`. Both use SHA-256 and store only the 64-character hex digest. |
| **Policy Options** | **Option E1 (Ordered Map Serialization):** Enforce `SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS` in Jackson `ObjectMapper` to guarantee deterministic hashing regardless of JVM map order.<br/>**Option E2 (Raw Text Storage):** Store raw payload. (REJECTED: privacy risk). |
| **Security & Privacy Implications** | Storing only the SHA-256 digest adheres strictly to GDPR Art. 5 data minimization. |
| **Data Integrity Implications** | Option E1 prevents false 409 conflicts caused by nondeterministic map key ordering in `formAnswers`. |
| **Required Approver** | Principal Software Engineer. |
| **Approval Status** | **APPROVED (Option E1)**. |
| **Implementation Consequences** | Verified in unit tests. |

---

### Decision F — Lifecycle of Incomplete / Failed Operations

| Field | Detail |
|---|---|
| **Decision ID** | **DEC-GOV-06** |
| **Business Question** | Can failed or aborted operations corrupt the submission ledger or counter? |
| **Current Implementation** | In `JobApplicationServiceImpl`, the application row, counter increment, and ledger row join a single `@Transactional` boundary. If an exception occurs, the transaction rolls back atomically. Zero ledger rows or counter increments are committed.<br/>In `IdempotencyService`, failed operations are marked `FAILED` in `api_idempotency_records` to allow client retries with the same key. |
| **Policy Options** | **Option F1 (Transactional Atomicity - Status Quo):** All database mutations commit or roll back together. Failed operations in cache are retryable immediately.<br/>**Option F2 (Non-Transactional Ledger Outbox):** Write ledger via asynchronous outbox. (REJECTED: creates race conditions). |
| **Security & Privacy Implications** | Rollback leaves no orphaned PII in the database. |
| **Data Integrity Implications** | Guaranteed 1:1 atomicity between `job_applications`, `applications_count`, and `job_application_submission_ledger`. |
| **Required Approver** | Database Reliability Engineer. |
| **Approval Status** | **APPROVED (Option F1)**. Verified by `testRollbackLeavesNoPartialLedgerOrCounterUpdate`. |
| **Implementation Consequences** | None; existing architecture conforms to Option F1. |

---

## 4. Recommended Policy Matrix

| Policy Area | Recommended Decision | Status | Required Signoff |
|---|---|---|---|
| **Retention Period** | 365-day detailed deduplication, followed by baseline count aggregation | **PENDING APPROVAL** | Product Owner + DPO |
| **Account Erasure** | Anonymize ledger (`applicant_user_id=NULL`), immediate cache purge | **PENDING APPROVAL** (Cache purge live) | Legal / Privacy Counsel |
| **Replay Scope** | Two-tier hierarchy (24h snapshot cache + permanent ledger) | **APPROVED** | Lead API Architect |
| **Idempotency Key Scope** | Actor + operation scoped for 24h; per-job permanent | **PENDING APPROVAL** | API Governance Board |
| **Payload Integrity** | Canonical SHA-256 hash storage; zero raw text in ledger | **APPROVED** | Lead Security Engineer |
| **Failure Recovery** | Atomic transaction rollback; cache lock expiration | **APPROVED** | Database Reliability Engineer |

---

## 5. Security and Privacy Review

1. **Identifier Linkability:** The `job_application_submission_ledger` table stores `applicant_user_id` and `application_id`. These are internal pseudo-identifiers. Upon user account purge, adopting Decision B (nullifying `applicant_user_id`) completely severs linkability while retaining aggregate counts.
2. **Cache Data Minimization:** `api_idempotency_records` stores full JSON response payloads. Because response payloads contain candidate email and name, adding `DELETE FROM api_idempotency_records WHERE LOWER(actor_email) = :email` to `purgeUserNative` in WS1.16 ensures immediate cleanup upon account deletion, rather than lingering for up to 24 hours.
3. **Cross-Tenant Authorization Gate:** Both `JobApplicationController` and `JobApplicationServiceImpl` validate the authenticated caller's identity (`UserPrincipal`) and resolve persisted company tenant membership prior to processing requests or returning replayed records. Replaying an idempotency key created by another user is impossible because queries are strictly scoped to the authenticated caller (`applicant_user_id = user.getId()`).
4. **Log Sanitization:** Sensitive payload fields (cover letter, dynamic form answers) and cleartext database passwords are never emitted to application logs.

---

## 6. Implementation Changes in WS1.16

1. **User Purge Privacy Hardening:**
   * [`UserServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/impl/UserServiceImpl.java): Added `"DELETE FROM api_idempotency_records WHERE LOWER(actor_email) = :email"` to `purgeUserNative` (line 318) to immediately purge cached API responses on account erasure.
   * [`SuperAdminServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/service/impl/SuperAdminServiceImpl.java): Added identical query to `purgeUserNative` (line 910).
2. **Dedicated Governance Test Suite Created:**
   * [`ApplicationLedgerDataGovernanceTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/application/ApplicationLedgerDataGovernanceTest.java): 5 unit tests validating entity defaults, data minimization (verifying absence of cover letter/notes fields), 409 conflict exception mapping, deleted application 404 behavior, and absence of JPA foreign keys.
3. **Audit Documentation Delivered:**
   * [`docs/architecture/enterprise-audit/ws1-16-application-ledger-data-governance.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/enterprise-audit/ws1-16-application-ledger-data-governance.md).
4. **Defect Register Reconciled:**
   * Updated `EA-15` in `docs/architecture/enterprise-audit/defect-register.md`.

---

## 7. Test Results

| Suite / Test Group | Execution Target | Tests Run | Passed | Failures | Errors | Skipped | Status / Provenance |
|---|---|---|---|---|---|---|---|
| **Governance Unit Suite** (`ApplicationLedgerDataGovernanceTest`) | JVM / Unit | **5** | **5** | **0** | **0** | **0** | **Passed** (Maven exit 0) |
| **Harness Safety Suite** (`PostgresTestEnvironmentSafetyTest`) | JVM / Unit | **7** | **7** | **0** | **0** | **0** | **Passed** (Maven exit 0) |
| **PostgreSQL Integration Discovery (7 classes)** | PostgreSQL (Host, No Docker) | **36** | **0** | **0** | **0** | **36** | **Discovered & Skipped** (Docker unavailable; 0 host DB connections; exit 0) |
| **Focused H2 Regression Suite** | H2 (In-memory) | **39** | **39** | **0** | **0** | **0** | **Passed** (Maven exit 0) |
| **Full Main & Test Compilation** | javac [release 21] | 3,422 main / 554 test | 3,976 | 0 | 0 | 0 | **Clean compilation** (`mvnw test-compile` exit 0) |

---

## 8. Defect Register Updates (EA-15 Reconciliation)

In [`docs/architecture/enterprise-audit/defect-register.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/enterprise-audit/defect-register.md):
* **EA-15 (`job_postings.applications_count` & Ledger):** Updated to reflect the formal completion of the WS1.16 governance register. The unapproved 30-day proposal is formally rejected; Decisions A (retention), B (erasure), and D (scoping) are cataloged as **PENDING APPROVAL**. Purge user integration for API cache records is implemented. Live PostgreSQL concurrency verification remains BLOCKED pending CI runner execution.

---

## 9. Readiness Gates Status & Module 06 Decision

### Authoritative Readiness Gates Re-evaluation

| Gate | Status | Required Action for Closure |
|---|---|---|
| **Gate 1: Clean Baseline (BLK-01)** | **BLOCKED** | Review and reconcile 265 modified tracked files and 545 untracked files. |
| **Gate 2: Candidate Bounded Context** | **FAIL / BLOCKED** | Modular monolith; no approved single candidate service or measured deployment need. |
| **Gate 3: Single Writer & Table Ownership** | **FAIL / BLOCKED** | Shared entity writes across packages; data ownership matrix pending. |
| **Gate 4: Recruiter Authorization** | **PASS** | Completed in WS1.12 (90 tests passing). |
| **Gate 5: Candidate Status & Counter Control** | **PASS** | Completed in WS1.3 (server-initialized counter, role-limited transitions). |
| **Gate 6: Counter/Ledger PostgreSQL (BLK-03)** | **BLOCKED** | Test harness, safety validators, CI workflow, and 36 test methods ready; awaiting live CI execution. |
| **Gate 7: Data Governance Decisions** | **BLOCKED** | Executive signoff required for Decisions A (retention) and B (account erasure). |
| **Gate 8: API / Event Compatibility** | **PARTIAL** | Versioned contracts exist; complete cutover plan pending. |
| **Gate 9: Independent Build & Deploy** | **FAIL** | Core scope of Module 06; cannot begin until prerequisite gates pass. |
| **Gate 10: Migration Tooling & Backup (BLK-02)** | **FAIL / BLOCKED** | Automated migration tool (Flyway/Liquibase) needed to govern 66 manual SQL scripts. |

### Final Decision: **STRICT NO-GO FOR MODULE 06**

Module 06 authorization remains strictly prohibited. No destructive commands were run, zero host database connections occurred, and all existing repository modifications remain preserved.
