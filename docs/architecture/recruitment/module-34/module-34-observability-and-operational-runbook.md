# Module 34 — Observability & Operational Runbook

## 1. Metrics & Health Indicators
The background engine maintains real-time operational counters accessible via `/api/v1/recruitment/jobs/metrics`:
- `jobsClaimedTotal`: Total jobs claimed across all active workers.
- `jobsCompletedSuccessTotal`: Successfully executed jobs.
- `jobsFailedTotal`: Failures encountered across all handlers.
- `jobsRetriedTotal`: Retry attempts scheduled.
- `jobsDeadLetterTotal`: Backlog of exhausted dead-letter jobs.
- `staleClaimsRecoveredTotal`: Abandoned leases reclaimed from crashed instances.

## 2. Operational Alert Thresholds
| Metric / Condition | Warning Threshold | Critical Threshold | Remediation Action |
|---|---|---|---|
| Dead Letter Queue Size | > 5 jobs | > 25 jobs | Inspect `/api/v1/recruitment/jobs/dead-letter`, resolve underlying network/auth cause, and trigger manual retry. |
| Stale Claims Rate | > 2 per hour | > 10 per hour | Investigate container crashes or OOM events on worker nodes. |
| Retry Wait Backlog | > 100 jobs | > 500 jobs | Check downstream email provider status and rate limits. |

## 3. Incident Response Playbook
### Incident: Downstream SMTP Outage
1. **Symptom:** `jobsFailedTotal` rises sharply with `TRANSIENT_NETWORK` or `TRANSIENT_SERVICE_UNAVAILABLE`.
2. **Behavior:** `BackgroundJobOrchestrationEngine` automatically places failing notifications into `RETRY_WAIT` with exponential backoff up to 1 hour.
3. **Resolution:** Once SMTP recovers, jobs automatically execute upon reaching `nextAttemptAt`. No manual intervention is needed unless `maxAttempts` is reached.
4. **Post-Recovery:** Check `dead-letter` endpoint. Any jobs that exhausted attempts can be bulk-retried via `POST /api/v1/recruitment/jobs/{jobId}/retry`.

