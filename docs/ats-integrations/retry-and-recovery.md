# MODULE 45 — Delivery Reliability, Retry Policy & Failure Recovery

### 1. Delivery Pipeline & Asynchronous Dispatch

Webhook events are triggered by canonical domain changes (such as `JOB_POSTING_CREATED`, `APPLICATION_SUBMITTED`).
- Events are captured into transactional outbox records.
- Asynchronous batch polling dispatches deliveries in batches.
- Payloads are mapped and minimized via `WebhookPayloadMapper`.

### 2. Bounded Exponential Backoff with Jitter

For transient failures (HTTP 429 Too Many Requests, HTTP 502/503/504 Bad Gateway / Unavailable, socket timeouts):
- Initial delay: 5 seconds.
- Exponential multiplier: 2.0.
- Jitter factor: Uniform random variation between 0.8x and 1.2x to prevent thundering herd problems.
- Maximum attempts: 5.
- Maximum backoff interval: 3600 seconds (1 hour).

### 3. Failure Classification

| Error Category | HTTP Codes / Symptoms | Retry Policy | Outcome |
|:---|:---|:---|:---|
| **Rate Limited** | HTTP 429 | Retry with `Retry-After` header honor | Retried |
| **Transient Downstream** | HTTP 502, 503, 504 | Exponential backoff | Retried |
| **Network Timeout** | Connection / Read timeout | Exponential backoff | Retried |
| **Authentication Failure** | HTTP 401, 403 | Non-retryable | Immediately marked FAILED |
| **Invalid Payload** | HTTP 400, 422 | Non-retryable | Immediately marked FAILED |
| **SSRF Rejection** | Loopback / Private IP | Non-retryable | BLOCKED |

### 4. Dead-Letter Storage & Operator Replay

When a webhook delivery exhausts all 5 configured retry attempts:
1. Delivery record transitions to `EXHAUSTED`.
2. Stored in `WebhookDeadLetter` repository with sanitized failure reason, attempt count, and last response body snippet.
3. Accessible via `/api/webhooks/recovery/dead-letters` for authorized inspection.
4. Authorized operators (`COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN`) can trigger manual re-delivery via `/api/webhooks/recovery/dead-letters/{id}/replay`.
5. Replay actions are permanently recorded in the audit log.
