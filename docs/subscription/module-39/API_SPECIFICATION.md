# Operational API Specification — Super Admin Background Job Operations

Base Paths: `/api/v1/admin/jobs`, `/api/super-admin/jobs`  
Authorization: Requires `ROLE_SUPER_ADMIN`

---

## 1. Job Orchestration Metrics
`GET /api/v1/admin/jobs/metrics`

### Response 200 OK
```json
{
  "success": true,
  "message": "Job orchestration metrics retrieved",
  "data": {
    "pendingCount": 15,
    "scheduledCount": 8,
    "runningCount": 2,
    "retryWaitCount": 3,
    "succeededCount": 12450,
    "failedCount": 0,
    "deadLetterCount": 1,
    "cancelledCount": 5,
    "oldestPendingAgeSeconds": 12,
    "jobsClaimedCount": 12480,
    "jobsCompletedSuccessCount": 12450,
    "jobsFailedCount": 29,
    "jobsRetriedCount": 28,
    "jobsDeadLetterCount": 1,
    "staleClaimsRecoveredCount": 0
  }
}
```

---

## 2. Paginated Jobs Search
`GET /api/v1/admin/jobs`

### Query Parameters
- `status` (optional): `PENDING`, `SCHEDULED`, `RUNNING`, `RETRY_WAIT`, `SUCCEEDED`, `FAILED`, `DEAD_LETTER`, `CANCELLED`
- `jobType` (optional): e.g. `SUBSCRIPTION_RENEWAL_SCAN`, `PAYMENT_RECOVERY`
- `tenantId` (optional): Tenant identifier
- `page` (optional, default: 0)
- `size` (optional, default: 20)

---

## 3. Job Details and Execution History
`GET /api/v1/admin/jobs/{jobId}`

Returns the full job metadata along with all attempts recorded in `background_job_executions`.

---

## 4. Manual Retry for Failed / Dead-Letter Job
`POST /api/v1/admin/jobs/{jobId}/retry`

Resets the job status to `PENDING`, sets `next_attempt_at = now`, clears claim leases, and records administrative actor notes.

---

## 5. Job Cancellation
`POST /api/v1/admin/jobs/{jobId}/cancel`

Cancels a pending or scheduled job. Returns `400/IllegalStateException` if the job has already completed.

---

## 6. Trigger Immediate Sweep
`POST /api/v1/admin/jobs/dispatch-now`

Forces an immediate sweep of eligible background jobs across the cluster.

---

## 7. Pause & Resume Recurring Schedules
`POST /api/v1/admin/jobs/definitions/{jobType}/pause`  
`POST /api/v1/admin/jobs/definitions/{jobType}/resume`
