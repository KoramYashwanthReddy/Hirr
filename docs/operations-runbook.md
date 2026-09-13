# Operations & Diagnostics Runbook

## Diagnostic Endpoints
- `/actuator/health` â€” Overall application status
- `/actuator/info` â€” Application build details
- `/actuator/metrics` â€” Micrometer metrics index

## Request Tracing
Every incoming HTTP request receives or forwards an `X-Request-ID` header.
Logs contain structured `requestId` and `clientIp` context via MDC for cross-log correlation.

## Common Incidents

### 1. High CPU / Thread Exhaustion
- Inspect active connection count on PostgreSQL.
- Check thread metrics via `/actuator/metrics/jvm.threads.live`.

### 2. Rate Limit (HTTP 429)
- Clients exceeding 100 req/min (or 15 req/min on `/api/auth/*`) receive HTTP 429 with `Retry-After: 60`.