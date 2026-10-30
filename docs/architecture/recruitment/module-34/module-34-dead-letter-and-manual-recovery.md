# Module 34 — Dead Letter & Manual Recovery

## 1. Dead-Letter Queue (DLQ) Mechanics
When a background job exceeds its configured `maxAttempts` or encounters a `PERMANENT` error, it is transitioned to `JobStatus.DEAD_LETTER`:
- `status = DEAD_LETTER`
- `claimToken = null`, `claimUntil = null`, `ownerWorkerId = null`
- `failureReason = <sanitized error message>`
- `jobsDeadLetterCount` metric is incremented.

Dead-letter jobs remain in PostgreSQL for inspection, preventing silent data loss while halting automated infinite retry loops.

## 2. Controlled Operator Remediation
Authorized administrators (`SUPER_ADMIN`, `COMPANY_ADMIN`) can manage dead-letter jobs via `RecruitmentJobOperationsController`:

1. **Inspection:** `GET /api/v1/recruitment/jobs/dead-letter` lists all exhausted jobs with their error details and stack traces.
2. **Manual Retry:** `POST /api/v1/recruitment/jobs/{jobId}/retry` resets the job state to `PENDING`, sets `nextAttemptAt = now`, and audits the operator action in Module 33 audit log.
3. **Cancellation:** `POST /api/v1/recruitment/jobs/{jobId}/cancel` transitions the job to `CANCELLED` if the underlying condition is no longer relevant (e.g. candidate withdrew application).

