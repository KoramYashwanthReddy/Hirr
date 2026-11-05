# Module 24 — Job Cancellation, Rescheduling, and Escalation Architecture

## 1. Domain Requirements & Rationale

In recruitment workflows, schedules are highly dynamic:
1. **Interview Cancellations & Modifications**: When a recruiter or candidate cancels or reschedules an interview in `hyrrapp-interview-service`, any pending reminder jobs (e.g. 24 hours prior, 1 hour prior) must be cancelled immediately. Sending an interview reminder for a cancelled interview causes severe candidate confusion and brand damage.
2. **Entity-Level Invalidation**: A single business entity (e.g. an interview with `id = "interview-999"`) may have multiple reminder jobs scheduled across different channels and intervals. Upstream services must be able to cancel all associated jobs in a single call without having to maintain job ID mappings.
3. **Overdue Task Escalation**: If critical jobs (e.g. candidate document verification, urgent interview confirmations) remain unexecuted or repeatedly fail past an operational SLA threshold, the system must trigger automated escalations to supervisors or administrators.

---

## 2. Cancellation Architecture

```mermaid
flowchart TD
    CancelReq["Cancellation Request\n(By Job ID OR By Target Entity)"] --> CheckStatus{"Is Job Status in\n(SCHEDULED, RETRY_WAIT)?"}
    
    CheckStatus -- "Yes" --> CancelAtomic["Atomically UPDATE scheduled_jobs\nSET status='CANCELLED', cancelled_reason=...\nWHERE id = :id AND status IN ('SCHEDULED', 'RETRY_WAIT')"]
    CancelAtomic --> AuditSuccess["Log CANCELLED Event in\nscheduled_job_executions\nReturn Success"]
    
    CheckStatus -- "RUNNING" --> RejectRunning["Reject or Await Lease:\nJob currently executing on active worker.\nWorker will check cancellation flag before side effects."]
    
    CheckStatus -- "COMPLETED / ALREADY CANCELLED" --> NoOp["Idempotent No-Op\nReturn Existing Status"]
```

---

## 3. Implementation Details

### 3.1 Individual Job Cancellation
When a request is submitted via `POST /api/v1/admin/background-jobs/{id}/cancel` or `POST /internal/v1/background-jobs/{id}/cancel`:
```java
@Transactional
public ScheduledJobResponse cancelJob(Long jobId, CancelJobRequest request) {
    ScheduledJob job = scheduledJobRepository.findById(jobId)
        .orElseThrow(() -> new EntityNotFoundException("Job not found: " + jobId));

    if (job.getStatus() == ScheduledJobStatus.COMPLETED) {
        throw new IllegalStateException("Cannot cancel a completed job");
    }
    if (job.getStatus() == ScheduledJobStatus.CANCELLED) {
        return ScheduledJobResponse.fromEntity(job);
    }

    int rows = scheduledJobRepository.cancelJob(
        jobId, 
        request.getReason() != null ? request.getReason() : "Cancelled by user/system", 
        Instant.now()
    );

    if (rows == 0 && job.getStatus() == ScheduledJobStatus.RUNNING) {
        throw new IllegalStateException("Job is currently running and cannot be cancelled synchronously");
    }

    // Append execution audit record
    recordExecutionAudit(job, "CANCELLED", null, "Job cancelled: " + request.getReason());
    return ScheduledJobResponse.fromEntity(jobRepository.findById(jobId).get());
}
```

### 3.2 Bulk Cancellation by Target Entity
When an interview is cancelled or an application rejected, the producing service calls:
`POST /internal/v1/background-jobs/cancel-by-entity?entityType=INTERVIEW&entityId=int-888&tenantId=tenant-corp`

The atomic repository query cancels all matching jobs in one database round-trip:
```sql
UPDATE scheduled_jobs
SET status = 'CANCELLED',
    cancelled_reason = :reason,
    cancelled_at = :now,
    updated_at = :now
WHERE target_entity_type = :targetEntityType
  AND target_entity_id = :targetEntityId
  AND tenant_id = :tenantId
  AND status IN ('SCHEDULED', 'RETRY_WAIT')
```
This guarantees that all reminder jobs for that interview are invalidated atomically before the interview cancellation API responds to the user.

---

## 4. Rescheduling Semantics

When an interview time is modified, existing jobs can be rescheduled rather than recreating them:
1. The new execution timestamp `scheduledAt` is provided via `POST /internal/v1/background-jobs/{id}/reschedule`.
2. The scheduler verifies that the job is not already completed:
```java
@Transactional
public ScheduledJobResponse rescheduleJob(Long jobId, RescheduleJobRequest request) {
    ScheduledJob job = scheduledJobRepository.findById(jobId)
        .orElseThrow(() -> new EntityNotFoundException("Job not found: " + jobId));

    if (job.getStatus() == ScheduledJobStatus.COMPLETED) {
        throw new IllegalStateException("Cannot reschedule a completed job");
    }

    job.setScheduledAt(request.getNewScheduledAt());
    job.setStatus(ScheduledJobStatus.SCHEDULED);
    job.setRetryCount(0); // Reset retry counter on explicit reschedule
    job.setLastError(null);
    job.setFencingToken(job.getFencingToken() + 1);
    job.setUpdatedAt(Instant.now());

    ScheduledJob saved = scheduledJobRepository.save(job);
    recordExecutionAudit(saved, "RESCHEDULED", null, "Rescheduled to: " + request.getNewScheduledAt());
    return ScheduledJobResponse.fromEntity(saved);
}
```

---

## 5. Overdue Job Detection and Escalation

### 5.1 Escalation SLA Evaluation
Jobs can be configured with an `escalation_timeout_seconds` or marked with `escalation_enabled = true`. The background scheduler includes an escalation sweeper:
```java
@Scheduled(fixedDelay = 60000)
public void sweepAndEscalateOverdueJobs() {
    Instant threshold = Instant.now().minus(Duration.ofMinutes(15));
    List<ScheduledJob> overdueJobs = scheduledJobRepository.findOverdueJobsForEscalation(threshold);

    for (ScheduledJob job : overdueJobs) {
        escalateOverdueJob(job);
    }
}
```

### 5.2 Automated Escalation Workflow
When a critical job (e.g. `ESCALATION_REMINDER` or an interview reminder for an executive panel) exceeds its overdue SLA:
1. The system creates an escalation notification dispatched to the hiring team or tenant administrators with `priority = CRITICAL`.
2. The event is recorded in `scheduled_job_executions` with `failure_classification = ESCALATED_OVERDUE`.
3. The job's internal flag `escalated = true` is set, preventing repetitive alert storms.

---

## 6. Verification and Test Evidence

In `Module24BackgroundJobSchedulingAndRecoveryTest.java`:
- **Scenario 9 (`testJobCancellation`)**: Verifies that an individual scheduled job is cancelled, marked `CANCELLED` with the specific reason, and produces an audit record.
- **Scenario 10 (`testJobCancellationByEntity`)**: Confirms that calling `cancelByEntity` with `entityType=INTERVIEW` and `entityId=int-101` cancels multiple reminders in one operation.
- **Scenario 11 (`testJobRescheduling`)**: Proves that a scheduled job can be moved to a new execution time, resets retry counts, and advances its fencing token.
- **Scenario 12 (`testOverdueJobEscalation`)**: Verifies that an overdue job is identified and triggers an escalation alert without altering its primary audit integrity.

