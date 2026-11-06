# Module 14 — Asynchronous Processing, Event Orchestration & Failure Recovery Audit Report

**Date:** 2026-11-06  
**Application:** HirrApp Modular Monolith  
**Focus:** Resume Intelligence Pipeline Asynchronous Orchestration, Event Publishing, Idempotency & Failure Recovery

---

## 1. Existing Processing Architecture Audit

### 1.1 Ingestion & Upload Flow (Modules 02 & 04)
- When a candidate uploads a resume file (`CandidateResumeServiceImpl.uploadResume` or `uploadResumeVersion`):
  1. File is validated (extension, mime type, size, checksum).
  2. Malware scan is executed (fail-closed check for infected files).
  3. Physical bytes stored via `DocumentStorageService`.
  4. `UserDocument` persisted in PostgreSQL with category `RESUME`.
  5. `ResumeVersion` entity created (`versionNumber = 1` or incremental) with status `INITIALIZING`.
  6. Document parsing result entity initialized with status `PENDING`.

### 1.2 Processing Services (Modules 03–13)
All existing processing services in `com.hyrrapp.modules.resumeintelligence` are self-contained Spring services:
- **Module 03:** `DocumentTextExtractionService` — normalizes raw text, character & line counts, OCR diagnostic check.
- **Module 05:** `ResumeFormatCompatibilityService` — layout adaptation, column linearization, structural blocks.
- **Module 06:** `ResumeSectionRecognitionService` — FSM section recognition, boundary detection.
- **Module 07:** `ResumeContactExtractionService` — personal identity, emails, phones, locations, social links.
- **Module 08:** `ResumeExperienceExtractionService` — employment history, job titles, date ranges, bullets.
- **Module 09:** `ResumeQualificationsExtractionService` — education, certifications, projects, languages.
- **Module 10:** `ResumeSkillCanonicalizationService` — enterprise taxonomy lookup (exact, alias, normalized).
- **Module 11:** `ResumeEmploymentTimelineService` — interval duration calculation, overlap and gap analysis.
- **Module 12:** `ResumeQualityAssessmentService` — rule-based completeness scoring (0–100), issues, recommendations.
- **Module 13:** `ResumeExtractionProvenanceService` — character offset mapping, source snippets, deterministic confidence scoring.

### 1.3 Missing Asynchronous Capabilities Identified
1. **Synchronous Execution:** Each stage was previously triggered synchronously on demand via separate HTTP REST calls or sequential user clicks.
2. **Lack of Stage Dependency Coordination:** If a user skipped directly to quality assessment or timeline calculation without section extraction, the service had to lazily attempt upstream calls or gracefully degrade.
3. **No Persistent Job State:** There is currently no persistent entity tracking overall asynchronous job lifecycle, active stage, percentage progress, or worker leases.
4. **No Failure Recovery or Crash Reconciliation:** If an application server restarts during processing, running tasks are lost without resume or recovery.
5. **No Built-in Retry with Exponential Backoff:** Transient failures (e.g. temporary database lock timeout) cause immediate failure without automated retry.

---

## 2. Infrastructure Evaluation & Decisions

| Infrastructure Option | Feasibility in HirrApp | Recommendation | Architectural Justification |
| :--- | :--- | :--- | :--- |
| **Apache Kafka / RabbitMQ** | ❌ Unjustified Overhead | **Rejected** | HirrApp is a modular monolith. Introducing an external broker introduces operational complexity, broker clustering, and external failure domains without necessity. |
| **Redis Queue (Pub/Sub or Streams)** | ⚠️ Not Inherently Durable | **Rejected for State** | Redis in HirrApp is configured for cache and transient data. It does not provide ACID transactional guarantees with PostgreSQL resume version state. |
| **PostgreSQL-Backed Persistent Job Queue** | ✅ Native, ACID, Durable | **Selected** | Perfectly fits the modular monolith architecture. Provides transactional consistency between `resume_versions` and `resume_processing_jobs`, supports atomic row-level claiming (`FOR UPDATE SKIP LOCKED`), and survives crashes. |
| **Spring ThreadPoolTaskExecutor** | ✅ Native, Bounded Concurrency | **Selected** | Provides bounded worker thread pools with configurable queue capacity and graceful shutdown. |
| **Spring Application Events** | ✅ In-Process Eventing | **Selected** | Lightweight, non-blocking lifecycle notifications for in-process consumers. |

---

## 3. Workflow Stages & Dependency Graph

```mermaid
flowchart TD
    S1[1. Ingestion Validation] --> S2[2. Text Extraction]
    S2 --> S3[3. Layout Adaptation]
    S2 --> S4[4. Section Recognition]
    S4 --> S5[5. Contact Extraction]
    S4 --> S6[6. Experience Extraction]
    S4 --> S7[7. Qualifications Extraction]
    S4 --> S8[8. Skill Canonicalization]
    S6 --> S9[9. Timeline Intelligence]
    S5 --> S10[10. Quality Assessment]
    S6 --> S10
    S7 --> S10
    S8 --> S10
    S9 --> S10
    S10 --> S11[11. Provenance Integration]
    S11 --> S12[12. Finalization]
```

---

## 4. State Machine & Transitions

### 4.1 Job States
- `QUEUED`: Enqueued, waiting for worker thread.
- `RUNNING`: Actively executing workflow stages.
- `RETRY_WAIT`: Paused awaiting backoff delay before next attempt.
- `COMPLETED`: All required stages and finalization finished successfully.
- `FAILED`: Terminally failed after retries exhausted or non-recoverable error.
- `CANCELLED`: Cancelled by candidate or administrator.

### 4.2 Stage States
- `PENDING`: Awaiting prerequisites.
- `READY`: Prerequisites satisfied, eligible for worker claim.
- `RUNNING`: Actively being executed.
- `COMPLETED`: Successfully executed.
- `FAILED`: Failed with error details.
- `SKIPPED`: Safely bypassed due to non-applicability.
- `RETRY_WAIT`: Scheduled for re-execution.
- `CANCELLED`: Bypassed due to job cancellation.

---

## 5. Recovery & Idempotency Strategy
- **Lease Timeout & Heartbeat:** Active jobs record `lease_worker_id` and `lease_expires_at` (e.g. 5 minutes). A scheduled reconciler recovers stale jobs if the worker crashed.
- **Idempotent Stage Re-Execution:** Every stage checks existing results before re-executing; completed results are updated or reused without duplicating database records.
- **Failure Classification:**
  - *Recoverable:* Connection timeouts, deadlock/serialization failures, temporary storage access issues.
  - *Non-Recoverable:* Malware detected, unsupported file format, corrupted bytes, access denied.

---

## 6. Action Plan
1. **Schema & Migration:** Table `resume_processing_jobs`, `resume_processing_stages`, `resume_processing_attempts`.
2. **Domain Models & Enums:** Enums for job status, stage type, stage status, failure category.
3. **Queue & Worker Engine:** Database-backed claim mechanism with bounded thread pool.
4. **Orchestrator:** Dependency-aware stage sequencer calling Modules 02–13.
5. **REST APIs & Security:** Controller endpoints for start, status, stages, attempts, retry, and cancellation with IDOR protection.
6. **Frontend UI:** Integrated live processing progress bar, stage timeline, auto-polling with backoff, retry and cancel buttons following the strict 4-file rule.
7. **Automated Verification:** Unit tests for state machine, retries, idempotency, security, and full regression.

