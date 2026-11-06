# Module 14 — Asynchronous Processing, Event Orchestration & Failure Recovery Completion Report

## 1. Executive Summary

Module 14 of HirrApp's Enterprise Resume Intelligence & Profile Enrichment platform implements an enterprise-grade, deterministic, brokerless **Asynchronous Processing, Event Orchestration & Failure Recovery Engine**.

The engine coordinates the end-to-end multi-stage resume processing pipeline across 12 distinct workflow stages, executing tasks asynchronously using a PostgreSQL-backed persistent job queue with lease-based locking, Spring Boot bounded thread pools, transactional event publication, automated retry policies with exponential backoff and jitter, cooperative cancellation, and automatic stale job recovery after application restarts.

---

## 2. Architecture & Design Principles

### 2.1 Pure Determinism & Zero Generative AI
- **No External Message Brokers:** Adheres strictly to the modular monolith architecture without introducing external brokers (no Kafka, RabbitMQ, or SQS). It uses PostgreSQL table-based claiming with bounded in-memory thread execution via Spring `ThreadPoolTaskExecutor`.
- **Pure Deterministic Pipeline Coordination:** Workflow stage transitions, dependency resolution, failure categorization, and retry intervals are 100% deterministic, rule-based, and reproducible without external model dependencies.
- **Topological Stage Dependency Enforcement:** Each of the 12 workflow stages strictly executes only after all prerequisite stages have attained a terminal success status (`COMPLETED` or `SKIPPED`).
- **Idempotent Job Submission:** Multiple concurrent or subsequent submission requests for the same document or resume version return the active running or queued job without duplicating tasks or re-running completed work.
- **Fail-Closed Security & Ownership Verification:** Enforces authenticated candidate ownership, rejecting unauthorized cross-candidate requests (`AccessDeniedException`) and refusing to process malware-flagged documents (`INFECTED`, `QUARANTINED`, `SCAN_FAILED`).
- **Cooperative Cancellation:** Cancellation requests instantly flag the persistent job record; executing workers verify cancellation state before executing each stage, gracefully aborting execution without data corruption.
- **Strict 4-File Frontend Rule:** Integrated into `frontend/app/user/resume-upload/` exclusively via `resume-upload.html`, `resume-upload.css`, `resume-upload.js`, and `resume-upload.api.js`.

---

## 3. Implemented Components

### 3.1 Database & Persistence
- **Migration Script:** `src/main/resources/db/manual/V157_1__resume_intelligence_async_orchestration.sql`
- **Schema Extension:** `src/main/resources/schema.sql` (appended tables `resume_processing_jobs`, `resume_processing_stages`, `resume_processing_attempts` with foreign keys, indexes, and unique constraints).
- **Entities:**
  - `com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity`
  - `com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingStageEntity`
  - `com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingAttemptEntity`
- **Repositories:**
  - `com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository`
  - `com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingStageRepository`
  - `com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingAttemptRepository`

### 3.2 Domain Enums & Models
- `ProcessingJobStatus`: `QUEUED`, `RUNNING`, `RETRY_WAIT`, `COMPLETED`, `FAILED`, `CANCELLED`.
  - Helper methods: `isTerminal()`, `canBeCancelled()`, `canBeRetried()`.
- `ProcessingStageType` (12 Stages):
  1. `INGESTION_VALIDATION` (no prereqs)
  2. `TEXT_EXTRACTION` (prereq: `INGESTION_VALIDATION`)
  3. `LAYOUT_ADAPTATION` (prereq: `TEXT_EXTRACTION`)
  4. `SECTION_RECOGNITION` (prereq: `TEXT_EXTRACTION`)
  5. `CONTACT_EXTRACTION` (prereq: `SECTION_RECOGNITION`)
  6. `EXPERIENCE_EXTRACTION` (prereq: `SECTION_RECOGNITION`)
  7. `QUALIFICATIONS_EXTRACTION` (prereq: `SECTION_RECOGNITION`)
  8. `SKILL_CANONICALIZATION` (prereq: `SECTION_RECOGNITION`)
  9. `TIMELINE_INTELLIGENCE` (prereq: `EXPERIENCE_EXTRACTION`)
  10. `QUALITY_ASSESSMENT` (prereqs: `CONTACT_EXTRACTION`, `EXPERIENCE_EXTRACTION`, `QUALIFICATIONS_EXTRACTION`, `SKILL_CANONICALIZATION`, `TIMELINE_INTELLIGENCE`)
  11. `PROVENANCE_INTEGRATION` (prereq: `QUALITY_ASSESSMENT`)
  12. `FINALIZATION` (prereq: `PROVENANCE_INTEGRATION`)
- `ProcessingStageStatus`: `PENDING`, `READY`, `RUNNING`, `COMPLETED`, `FAILED`, `SKIPPED`, `RETRY_WAIT`, `CANCELLED`.
- `FailureCategory`: `TRANSIENT_INFRASTRUCTURE` (retryable), `DATABASE_CONNECTIVITY` (retryable), `RESOURCE_EXHAUSTION` (retryable), `INVALID_DOCUMENT` (non-retryable), `UNSUPPORTED_FORMAT` (non-retryable), `SECURITY_SCAN_REJECTION` (non-retryable), `AUTHORIZATION_FAILURE` (non-retryable), `INTERNAL_PROCESSING_DEFECT` (non-retryable), `UNKNOWN` (non-retryable).
- DTOs:
  - `ResumeProcessingJobDto`
  - `ResumeProcessingStageDto`
  - `ResumeProcessingAttemptDto`
- Application Events:
  - `ResumeProcessingJobEvent`
  - `ResumeProcessingStageEvent`

### 3.3 Orchestrator & Worker Architecture
- **Async ThreadPool Configuration:** `ResumeProcessingAsyncConfig.java` defines `@Bean(name = "resumeProcessingTaskExecutor")`:
  - Core Pool Size: 4
  - Max Pool Size: 8
  - Queue Capacity: 50
  - Thread Name Prefix: `resume-proc-worker-`
  - Rejection Policy: `ThreadPoolExecutor.CallerRunsPolicy`
- **Orchestration Engine:** `ResumeProcessingOrchestratorImpl.java`:
  - Executes stages in sequence order after verifying prerequisites.
  - Updates stage status, measures runtime duration, increments completed stages count.
  - Dynamically computes progress percentage `(completedCount * 100) / totalStagesCount`, reaching 100% only upon `FINALIZATION`.
  - Classifies exceptions via `FailureCategory.classify()`.
  - Calculates exponential backoff with jitter for retryable errors.
  - Cooperatively checks `isCancelled()` prior to starting any stage.
- **Queue & Worker Execution Service:** `ResumeProcessingQueueServiceImpl.java`:
  - Enqueues jobs and executes tasks asynchronously on the worker pool.
  - Assigns unique worker IDs (`worker-xxxxxxxx`) and manages 5-minute lease heartbeats.
- **Periodic Reconciler Scheduler:** `ResumeProcessingScheduler.java`:
  - `@Scheduled(fixedDelay = 15000)` checks for elapsed retry intervals (`RETRY_WAIT`) and resumes stalled or abandoned jobs left in `RUNNING` status from server restarts.

### 3.4 Service Layer & REST Controller
- `ResumeProcessingJobService` & `ResumeProcessingJobServiceImpl`:
  - Enforces candidate authorization and malware scan verification.
  - Creates or returns active jobs idempotently.
  - Provides job cancellation and failed job retry workflows.
- REST Controller endpoints in `CandidateResumeController.java`:
  - `POST /api/v1/candidates/me/resumes/{id}/processing-jobs` (alias: `/start-processing`)
  - `GET /api/v1/candidates/me/resumes/{id}/processing-job` (alias: `/latest-processing-job`)
  - `GET /api/v1/candidates/me/processing-jobs/{jobId}`
  - `GET /api/v1/candidates/me/processing-jobs/{jobId}/stages`
  - `GET /api/v1/candidates/me/processing-jobs/{jobId}/attempts`
  - `POST /api/v1/candidates/me/processing-jobs/{jobId}/retry`
  - `POST /api/v1/candidates/me/processing-jobs/{jobId}/cancel`

---

## 4. Frontend UI Implementation (Strict 4-File Rule)

1. **`resume-upload.api.js`**:
   - `startResumeProcessingJob(resumeId, workflowType)`
   - `getLatestResumeProcessingJob(resumeId)`
   - `getResumeProcessingJob(jobId)`
   - `getResumeProcessingStages(jobId)`
   - `getResumeProcessingAttempts(jobId)`
   - `retryResumeProcessingJob(jobId)`
   - `cancelResumeProcessingJob(jobId)`
2. **`resume-upload.html`**:
   - Tab button: `<button type="button" class="ru-tab-btn" id="ru-tab-orchestration">⚡ Async Pipeline</button>`.
   - Viewer container: `<div class="ru-orchestration-box" id="ru-orchestration-box" style="display: none;"></div>`.
   - Footer action button: `<button type="button" class="ru-btn ru-btn-secondary" id="ru-run-orchestration-btn">⚡ Run Pipeline</button>`.
3. **`resume-upload.css`**:
   - Status badge styling (`ru-orch-status-queued`, `ru-orch-status-running`, `ru-orch-status-completed`, `ru-orch-status-failed`, `ru-orch-status-cancelled`, `ru-orch-status-retry_wait`).
   - Pulsing progress bar and container layout.
   - 12-stage workflow timeline cards with sequence numbering, duration, retry counts, and status pills.
   - Audit trail table for execution attempts with worker IDs, timestamps, and error classifications.
4. **`resume-upload.js`**:
   - Integrated `renderOrchestrationStatus(dataOrContainer, maybeContainer)` method.
   - Auto-polling with `startOrchestrationPolling(jobId)` and cleanup with `stopOrchestrationPolling()`.
   - Reloads upstream tabs automatically when pipeline finishes successfully.
   - Interactive buttons for Retrying failed jobs and Cancelling running jobs.

---

## 5. Automated Test Results & Verification

### 5.1 Backend Tests
- **Unit & State Engine Suite:** `ResumeProcessingStateEngineTest.java` (5 tests passing).
- **Service & Authorization Suite:** `ResumeProcessingJobServiceTest.java` (6 tests passing).
- **Controller REST API Suite:** `ResumeProcessingControllerTest.java` (5 tests passing).
- **Module 14 Suite Total:** **16 tests passing, 0 failures, 0 errors**.
- **Cumulative Regression across All Modules (02–14):** **221 tests passing across 25 suites with 0 failures and 0 errors**.

### 5.2 Frontend Tests
- **Module 14 Frontend Suite:** `frontend/tests/resume-async-orchestration.test.mjs` (10 tests passing).
- **Cumulative Frontend Regression:** **146 tests passing across 54 suites with 0 failures**.

---

## 6. Conclusion
Module 14 — Asynchronous Processing, Event Orchestration & Failure Recovery has been fully implemented, rigorously tested, and successfully integrated into HirrApp according to all enterprise architecture guidelines. The entire pipeline functions asynchronously, reliably, and deterministically without external message brokers or AI dependencies.

