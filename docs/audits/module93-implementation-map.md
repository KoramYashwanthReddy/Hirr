# Module 93 — Implementation Map & Governance Specification
## Background Job Processing, Retry Policies, Idempotency & Failure Recovery

**Phase 19:** Automation, Notifications & Integrations  
**Module:** 93 of 120  
**Status:** In Progress / ACTIVE  

---

### 1. Architectural Scope & Boundary Definition
- **Module 91 Boundary:** Executes asynchronous actions requested by workflow rules (`SUPPORT_AUTOMATION_ASYNC_ACTION`). Does not evaluate conditions or triggers.
- **Module 92 Boundary:** Executes background notification delivery (`NOTIFICATION_DELIVERY_DISPATCH`) calling Module 92's canonical `NotificationDispatchService`. Does not duplicate templates or channel preference rules.
- **Module 94 Boundary:** Does not build a general webhook subscription or external integration engine.
- **Module 95 Boundary:** Provides clean timestamps, safe errors, attempt histories, and operational status queries; does not duplicate the full failure investigation workspace.
- **Module 93 Core Scope:**
  - Durable job registration with SHA-256 payload checksums.
  - Atomic idempotency scope (`job_type`, `tenant_id`, `idempotency_key`).
  - Strict Job Type Registry blocking arbitrary class reflection, script injection, or shell execution.
  - Safe worker claiming via lease allocation (`worker_id`, `lease_expiry`).
  - Bounded exponential backoff with configurable jitter and retryable vs terminal classification.
  - Interrupted processing and restart recovery.
  - Stale lease recovery preventing orphaned processing jobs.
  - Dead-letter quarantine upon retry exhaustion with authorized, audited manual requeue.
  - Auditor Zero-Mutation Guard: `ROLE_SUPPORT_AUDITOR` is strictly read-only on all job mutations (enqueue, cancel, requeue, retry policies).

---

### 2. Job Lifecycle State Transitions
- `QUEUED` → `PROCESSING` (when claimed by worker lease)
- `SCHEDULED` → `PROCESSING` (when `scheduled_at <= now` and claimed)
- `PROCESSING` → `SUCCEEDED` (upon successful handler completion)
- `PROCESSING` → `RETRY_WAIT` (upon retryable failure where `attempts < max_attempts`)
- `RETRY_WAIT` → `PROCESSING` (when `next_attempt_at <= now` and claimed)
- `PROCESSING` → `FAILED` / `DEAD_LETTERED` (when attempts exhausted or terminal error occurs)
- `QUEUED` / `SCHEDULED` / `RETRY_WAIT` → `CANCELLED` (authorized cancellation)

---

### 3. Database Schema (`V295_7`)
- `support_background_jobs`
- `support_job_retry_policies`
- `support_job_execution_history`
- `support_job_dead_letter`
- `support_job_audit_events`

---

### 4. API Surface (`/api/v1/support/jobs/**`)
1. `GET /api/v1/support/jobs` — List background jobs with filters (type, status, tenant, correlationId).
2. `GET /api/v1/support/jobs/{jobId}` — Get job details, lease status, and execution history.
3. `POST /api/v1/support/jobs/enqueue` — Enqueue authorized background job with idempotency key.
4. `POST /api/v1/support/jobs/{jobId}/cancel` — Cancel eligible non-terminal job.
5. `GET /api/v1/support/jobs/dead-letter` — List dead-lettered quarantined jobs.
6. `POST /api/v1/support/jobs/dead-letter/{jobId}/requeue` — Revalidate payload and requeue dead-letter job.
7. `GET /api/v1/support/jobs/retry-policies` — List retry policies.
8. `POST /api/v1/support/jobs/retry-policies` — Create/update retry policy.
9. `GET /api/v1/support/jobs/types` — List registered supported job types.
10. `GET /api/v1/support/jobs/dashboard` — Operational metrics (queue depth, success rate, retry rate, dead-letter count).

