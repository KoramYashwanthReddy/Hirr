# Module 14: Retry Strategy, Backoff, and Dead-Letter Handling

## 1. Overview
Webhook event processing failures can arise from transient issues (e.g., temporary database disconnect, downstream gateway timeouts) or permanent issues (e.g., amount mismatch, malformed payload, missing transaction). HirrApp implements a disciplined retry strategy with bounded exponential backoff, dead-letter archiving, and stale processing lease recovery.

---

## 2. Error Categorization & Retry Eligibility

| Error Category | Classification | Policy | Example |
| :--- | :--- | :--- | :--- |
| `DATABASE_TIMEOUT`, `NETWORK_IO_ERROR`, `LOCK_ACQUISITION_FAILURE` | **Transient** | Eligible for automatic retry | Connection pool exhausted, transient lock contention |
| `AMOUNT_MISMATCH`, `CURRENCY_MISMATCH` | **Permanent** | Immediate `FAILED` (no retry) | Tampered payload or wrong invoice reference |
| `TRANSACTION_NOT_FOUND` | **Transient / Permanent** | Retry up to 3 times (in case order persistence is slightly delayed) then `DEAD_LETTERED` | Webhook arrived before internal order creation committed |
| `UNSUPPORTED_EVENT_TYPE` | **Benign / Ignored** | Marked `IGNORED_UNSUPPORTED` (no retry) | Informational event not handled by HirrApp |
| `INVALID_SIGNATURE` | **Security Failure** | Dropped at ingestion boundary; never enters processing queue | Spoofed or corrupt webhook delivery |

---

## 3. Bounded Exponential Backoff

For retryable errors, `nextRetryAt` is calculated using exponential backoff with full jitter:

$$\text{delaySeconds} = \min(\text{baseDelay} \times 2^{\text{attemptCount} - 1}, \text{maxDelay}) \pm \text{jitter}$$

- **Default Parameters**:
  - Max Attempts: `5`
  - Base Delay: `30 seconds`
  - Max Delay: `1,800 seconds (30 minutes)`
- Upon reaching `attemptCount >= maxAttempts`, the event is transitioned to **`DEAD_LETTERED`**.

---

## 4. Concurrency Guard & Stale Processing Leases

To ensure multiple background workers or nodes do not process the same event concurrently:
1. **Pessimistic Claim / Status Transition**:
   - Status transitions from `ACCEPTED` or `RETRY_SCHEDULED` to `PROCESSING` within a transaction.
   - Sets `lastAttemptAt = now()` and increments `attemptCount`.
2. **Optimistic Locking**:
   - The `@Version` column on `BillingWebhookEventEntity` prevents lost updates during concurrent processing.
3. **Stale Lease Recovery (`WebhookRetryScheduler`)**:
   - If a worker crashes while an event is in `PROCESSING` status, the record is not permanently lost.
   - The scheduler queries records where `status = 'PROCESSING'` and `lastAttemptAt < now() - 10 minutes`.
   - Stale events are reset to `RETRY_SCHEDULED` and rescheduled for execution.

---

## 5. Super Admin Manual Recovery

Dead-lettered or failed events can be inspected and manually re-processed via the Super Admin UI or REST endpoint:
- **Endpoint**: `POST /api/super-admin/billing/webhooks/{id}/retry`
- **Security**: Requires `ROLE_SUPER_ADMIN`
- **Behavior**:
  - Resets status to `ACCEPTED`.
  - Resets `nextRetryAt` to `now()`.
  - Dispatches immediate re-processing through `WebhookEventProcessingService`.
  - Writes an audit log record detailing the administrator who triggered the recovery.
