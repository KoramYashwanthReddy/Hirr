# HirrApp — Module 24: Administrative Operations, Monitoring & Observability
## Phase Zero Existing-System Audit Report

---

### 1. Existing Monitoring Capabilities

1. **Architecture Readiness & Diagnostics (Module 01 & 02)**:
   - `ResumeIntelligenceAdminController` (`/api/v1/admin/resume-intelligence/readiness`, `/components`, `/modules`, `/risks`, `/diagnostics`) provides static architectural inventory, 25-module roadmap state, and mock readiness sweeps.
   - It does not monitor real-time operational job execution, queue backlogs, failure classifications, or stage latencies.
2. **Platform System Health (Module 40 / SuperAdmin)**:
   - `SystemHealthAdminController` (`/api/admin/system-health/overview`) monitors high-level platform services, database ping, and log viewing.
   - It lacks domain-specific observability into the Resume Intelligence asynchronous execution pipeline, pipeline stage progressions, and candidate document processing jobs.

---

### 2. Existing Processing-State Model

1. **Job-Level State Machine (`ProcessingJobStatus`)**:
   - `QUEUED`: Enqueued in `resume_processing_jobs`, waiting for worker lease.
   - `RUNNING`: Leased by a worker process (`lease_worker_id`, `lease_expires_at`).
   - `RETRY_WAIT`: Scheduled for exponential backoff retry (`next_retry_at`).
   - `COMPLETED`: Terminal success state; all 12 sequential pipeline stages completed.
   - `FAILED`: Terminal failure state; unrecoverable failure or retry exhausted.
   - `CANCELLED`: User or admin cancelled job.
2. **Stage-Level State Machine (`ProcessingStageStatus`)**:
   - `PENDING`: Awaiting prior stage completion.
   - `READY`: Prerequisites satisfied, eligible for dispatch.
   - `RUNNING`: Actively executing.
   - `COMPLETED`: Finished successfully.
   - `FAILED`: Stage execution failed.
   - `SKIPPED`: Stage omitted due to workflow configuration or optional nature.
   - `RETRY_WAIT`: Waiting for stage-level retry.
   - `CANCELLED`: Aborted due to job cancellation.
3. **Pipeline Stages (`ProcessingStageType`)**:
   - 12 deterministic stages: `INGESTION_VALIDATION`, `TEXT_EXTRACTION`, `LAYOUT_ADAPTATION`, `SECTION_RECOGNITION`, `CONTACT_EXTRACTION`, `EXPERIENCE_EXTRACTION`, `QUALIFICATIONS_EXTRACTION`, `SKILL_CANONICALIZATION`, `TIMELINE_INTELLIGENCE`, `QUALITY_ASSESSMENT`, `PROVENANCE_INTEGRATION`, `FINALIZATION`.

---

### 3. Existing Failure and Retry Handling

1. **Failure Classification (`FailureCategory`)**:
   - Categorizes exceptions into retryable (`TRANSIENT_INFRASTRUCTURE`, `DATABASE_CONNECTIVITY`, `RESOURCE_EXHAUSTION`) and non-retryable (`INVALID_DOCUMENT`, `UNSUPPORTED_FORMAT`, `SECURITY_SCAN_REJECTION`, `AUTHORIZATION_FAILURE`, `INTERNAL_PROCESSING_DEFECT`, `UNKNOWN`).
2. **Candidate-Facing Retry (`ResumeProcessingJobService.retryJob`)**:
   - Implemented in Module 14, but strictly requires the calling user to be the candidate who owns the document (`authorizeJobAccess`).
   - Administrators and operations personnel have no administrative retry, manual recovery, or failure queue management endpoint.

---

### 4. Existing Logging and Correlation

1. **Logging Framework**:
   - Uses SLF4J / Logback with Spring Boot standard logging configuration.
   - Logging levels configured in `application.yaml`.
2. **Correlation Identifiers**:
   - Current jobs have `job_key` (`job_<documentId>_<timestamp>_<uuid>`).
   - While `job_key` provides unique identification, an explicit `correlation_id` column and MDC correlation tracking across asynchronous boundaries are missing.

---

### 5. Existing Administrative Controls

1. **Role Model**:
   - `ROLE_ADMIN` and `ROLE_SUPER_ADMIN` in `SecurityConfig.java`.
   - Evaluated via `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`.
2. **Audit Infrastructure**:
   - `SuperAdminAuditLogService.logAction(...)` writes immutable administrative activity into `super_admin_audit_logs`.
   - Module 23 established `candidate_reconciliation_audits` for reconciliation history.

---

### 6. Missing Operational Capabilities

1. **Administrative Operations Dashboard**: No UI for administrators to observe live resume-processing queues, stage latencies, success rates, or backlogs.
2. **Administrative Search & Filter API**: No server-side paginated endpoint to search and filter processing jobs by status, stage, error category, or correlation ID across all candidates.
3. **Failure Queue & Diagnostics**: No dedicated failure investigation queue displaying sanitized technical errors, attempt histories, and retry eligibility.
4. **Administrative Retry & Manual Recovery**: No safe administrative endpoint allowing operators to re-trigger failed processing jobs with audit logging and quota-safety.
5. **Real-Time Operational Metrics & Health**: No aggregated metrics endpoint calculating true processing volume, failure rates, average stage durations, or queue health indicators.

---

### 7. Required Backend Changes

1. **Entity Extension**:
   - Add `correlationId` field to `ResumeProcessingJobEntity` (mapped to `correlation_id VARCHAR(100)`).
2. **Repository Additions (`ResumeProcessingJobRepository`)**:
   - Add count methods by status (`countByStatus`).
   - Add average duration queries (`avgDurationMs`).
   - Add paginated search and filter query (`findFilteredJobs`).
   - Add failure distribution query methods.
   - Add stale lease check (`findByStatusAndLeaseExpiresAtBefore`).
3. **DTO Layer (`com.hyrrapp.modules.resumeintelligence.monitoring.dto`)**:
   - `ResumeProcessingOverviewMetricsDto`: Overview metrics, success/failure rates, average durations, active queues.
   - `ResumeProcessingJobSummaryDto`: Table item with sanitized error, masked candidate, stage progression, duration, and retry eligibility.
   - `ResumeProcessingJobDetailDto`: Full operational inspection view with stage timelines and attempt logs.
   - `ResumeProcessingFailureAnalysisDto`: Breakdown of failures by stage and category.
   - `ResumeProcessingRetryRequest` & `ResumeProcessingRetryResultDto`: Admin retry parameters and outcome.
   - `ResumeProcessingSubsystemHealthDto`: Real subsystem health indicators.
4. **Service Layer (`ResumeProcessingMonitoringService`)**:
   - Calculate accurate operational metrics using database queries.
   - Retrieve filtered processing jobs with pagination.
   - Execute authorized, quota-safe administrative retries with audit logging via `SuperAdminAuditLogService`.
   - Provide real subsystem health checks.
5. **REST Controller (`ResumeProcessingMonitoringController`)**:
   - Endpoints under `/api/v1/admin/resume-monitoring/` protected by `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`.

---

### 8. Required Frontend Changes

1. **Dashboard Interface (`frontend/app/admin/resume-monitoring/`)**:
   - `resume-monitoring.html`: Complete operational workspace with KPI metric cards, status distribution visualization, filter toolbar, processing jobs table, job inspection modal with stage timeline, failure queue modal, and retry confirmation dialog.
   - `resume-monitoring.css`: Responsive enterprise styles matching HyrrApp admin theme.
   - `resume-monitoring.api.js`: Authenticated API client for all administrative monitoring endpoints.
   - `resume-monitoring.js`: State manager, debounced filtering, pagination, and modal controllers.
2. **Navigation Integration**:
   - Add link in `frontend/app/admin/navigation/sidebar.html` under the `SYSTEM` section.

---

### 9. Required Schema Changes

1. **Migration Script**: `V163_1__resume_intelligence_admin_operations_and_monitoring.sql`:
   - Add `correlation_id VARCHAR(100)` column to `resume_processing_jobs` if not exists.
   - Add index `idx_proc_job_correlation` on `resume_processing_jobs(correlation_id)`.
   - Add composite index `idx_proc_job_status_created` on `resume_processing_jobs(status, created_at)`.
   - Add index `idx_proc_job_error_cat` on `resume_processing_jobs(last_error_category)`.

---

### 10. Existing Test Commands

- **Backend Tests**:
  `.\mvnw.cmd test "-Dtest=ResumeProcessingMonitoringServiceTest,ResumeDuplicateDetectionServiceTest,CandidateRecordReconciliationServiceTest"`
- **Frontend Tests**:
  `node --test frontend/tests/resume-monitoring.test.mjs frontend/tests/duplicate-reconciliation.test.mjs`

