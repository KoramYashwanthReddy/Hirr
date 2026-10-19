# Operations & Diagnostics Runbook

## Diagnostic Endpoints
- `/actuator/health` — Overall application status
- `/actuator/health/liveness` — Container liveness probe (HTTP 200)
- `/actuator/health/readiness` — Container traffic readiness probe (HTTP 200)
- `/actuator/info` — Application build details
- `/actuator/metrics` — Micrometer metrics index

### Calendar Subsystem Health
The calendar subsystem is registered under Actuator component `calendar`:
- **Subsystem**: `CALENDAR_AND_SCHEDULING`
- **Metrics reported**:
  - `totalEvents`: Total calendar events in database
  - `pendingReminders`: Queue of pending and retry-pending reminders
  - `failedReminders`: Reminders that reached max retry threshold
  - `connectedExternalAccounts`: Active external Google / Outlook accounts
  - `googleIntegration`: `CONFIGURED`, `INCOMPLETE`, or `DISABLED`
  - `microsoftIntegration`: `CONFIGURED`, `INCOMPLETE`, or `DISABLED`
  - `lastSchedulerRun`: Timestamp of latest reminder scheduler iteration
  - `schedulerConsecutiveFailures`: Count of consecutive scheduler loop failures

## Request Tracing
Every incoming HTTP request receives or forwards an `X-Request-ID` header.
Logs contain structured `requestId` and `clientIp` context via MDC for cross-log correlation.

## Common Incidents & Runbooks

### 1. High CPU / Database Connection Pool Saturation
- Inspect active connection count on PostgreSQL via `pg_stat_activity`.
- Inspect HikariCP pool metrics (`hikaricp.connections.active`, `hikaricp.connections.pending`).
- Adjust `HIKARI_MAX_POOL_SIZE` (default 20) in environment configuration if queueing persists.

### 2. Rate Limiting (HTTP 429)
- Clients exceeding 100 req/min (or 15 req/min on `/api/auth/*`) receive HTTP 429 with `Retry-After: 60`.
- Verify client IP or configure trusted reverse proxy forwarded headers (`X-Forwarded-For`).

### 3. Stranded Reminders After Application Crash
- The background `CalendarReminderScheduler` automatically executes `recoverStaleProcessingReminders()` at the start of each execution loop.
- Any reminder claimed in `PROCESSING` status older than 5 minutes is reset to `RETRY_PENDING` with immediate dispatch eligibility.

### 4. External Calendar OAuth Expiration / Disconnection
- If Google or Microsoft returns HTTP 401 during synchronization, `CalendarIntegrationService` marks the connection as `EXPIRED` or `ERROR` and records `last_sync_error`.
- The user is notified in the UI to reconnect their external calendar account without impacting internal interview scheduling.