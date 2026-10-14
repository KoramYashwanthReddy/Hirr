# Recruitment integration synchronization foundation (Module 16A)

## Scope

The foundation persists provider-neutral synchronization runs and Greenhouse
cursor checkpoints. It uses the existing integration instance ownership,
authorization, adapter registry, credential vault, async execution, scheduler,
and API response conventions. Calendar integration is not involved.

## State and execution

Runs move through `QUEUED -> RUNNING -> SUCCEEDED`, or to `FAILED`,
`RECOVERABLE`, or `CANCELLED`. A unique active key (`instance + operation`)
prevents duplicate active requests. JPA optimistic versioning protects updates;
the recovery scheduler atomically claims due recoverable runs.

The worker performs provider operations through the adapter registry. It stores
counts only; provider payloads and credentials are not persisted. Greenhouse
cursor checkpoints are written after each successfully processed page. A retry
resumes from the last durable cursor and is capped at three automatic retries
with bounded backoff. Manual retry is available for failed and recoverable runs.

`recordsImported` remains zero because no recruitment import handler is enabled.
Fetched provider records are not HirrApp candidates, jobs, or applications.

## API

All routes require authentication and server-side instance ownership checks:

```text
POST /api/v1/integrations/instances/{instanceId}/sync-runs
GET  /api/v1/integrations/instances/{instanceId}/sync-runs
GET  /api/v1/integrations/instances/{instanceId}/sync-runs/{runId}
POST /api/v1/integrations/instances/{instanceId}/sync-runs/{runId}/retry
POST /api/v1/integrations/instances/{instanceId}/sync-runs/{runId}/cancel
```

The create body contains only an adapter-supported operation, currently
`READ_JOBS`, `READ_CANDIDATES`, or `READ_APPLICATIONS` for Greenhouse.

## Persistence

`integration_sync_runs` stores status, safe counters, retry metadata,
ownership inherited from the integration instance, actor, and correlation ID.
`integration_sync_checkpoints` stores only operation progress and a bounded
provider cursor. No access tokens, refresh tokens, headers, or raw provider
payloads are stored. The PostgreSQL-compatible tables are appended to the
repository's existing `schema.sql` convention.

## UI and limitations

The existing integration instance drawer shows Greenhouse synchronization
actions and recent runs, including safe status, progress, retry, and error
information. Import, conflict resolution, external mappings, and productivity
providers remain unavailable and are not presented as completed capabilities.
