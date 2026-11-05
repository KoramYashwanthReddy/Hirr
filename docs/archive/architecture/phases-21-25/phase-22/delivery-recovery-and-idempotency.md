# Module 22 — Delivery Recovery and Idempotency

## 1. Bounded Delivery Recovery (`EmailDeliveryService.attemptSafeDeliveryRecovery`)

`EmailDeliveryService.attemptSafeDeliveryRecovery` and `EmailSuppressionAndRecoveryService.verifyAndPrepareForRetry` implement deterministic, bounded recovery for failed email delivery records:

1. **Ambiguous Outcome Protection (`UNKNOWN_OUTCOME`)**:
   - Any delivery record in `EmailSubmissionState.UNKNOWN_OUTCOME` (`NETWORK_TIMEOUT_AMBIGUOUS`) is **refused** automatic retry or failover (`AMBIGUOUS_OUTCOME_RETRY_BLOCKED`). Because a read timeout occurred after `DATA` transmission began, the upstream MTA may have accepted the message; blind retry would risk sending duplicate emails.
2. **Terminal State & Bounded Retry Budget Enforcement**:
   - Terminal states (`REJECTED`, `SUPPRESSED`, `PERMANENT_FAILURE`, `CONFIRMED_DELIVERED`, `HARD_BOUNCED`, `COMPLAINED`) cannot be retried.
   - When `attemptCount >= hyrrapp.email.max-retries` (default `3`), the record transitions to `PERMANENT_FAILURE` with `EmailDeliveryErrorCode.MAX_RETRIES_EXHAUSTED`.
3. **Pre-Retry Suppression & Module 15 Consent Re-Evaluation (Race Window Closure)**:
   - Immediately before executing a retry, `verifyAndPrepareForRetry` re-evaluates:
     - `evaluateSuppression(record.getRecipientEmail(), record.getTenantId(), record.getEmailType())`
     - `consentPolicyEvaluator.evaluateForRetry(record.getUserId(), linkedNotification)`
   - If the recipient hard-bounced, complained, or withdrew email consent while the retry was pending, the delivery record is transitioned to `EmailSubmissionState.SUPPRESSED` (`NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED`) without contacting any provider.
4. **Exponential Backoff with Jitter**:
   - `computeExponentialBackoffWithJitterMs(attemptNumber)` calculates bounded exponential backoff (`baseDelaySeconds = 30s`, `maxDelaySeconds = 900s`) with random jitter (`[0, expMs / 4)`).

---

## 2. Three-Layer Idempotency Architecture

| Layer | Mechanism | Duplicate / Conflict Behavior |
| :--- | :--- | :--- |
| **1. Outbound Submission Idempotency** | `NotificationDeliveryRecord.idempotencyKey` + `payloadSha256` | Duplicate request with identical payload returns `deduplicated = true` without resending; different payload on same key is rejected with `PAYLOAD_MISMATCH_IDEMPOTENCY_CONFLICT`. |
| **2. Provider Webhook Idempotency** | `uk_deliv_webhook_prov_evt UNIQUE (provider_id, provider_event_id)` on `email_delivery_webhook_events` | Duplicate webhook callback returns `WebhookProcessingOutcome.DEDUPLICATED` without double-incrementing soft-bounce counters or creating duplicate suppression rows. |
| **3. Monotonic State Ordering** | `EmailSubmissionState.canTransitionViaWebhookTo(targetState)` | Late `ACCEPTED` or `DEFERRED` webhooks arriving after `CONFIRMED_DELIVERED`, `HARD_BOUNCED`, or `COMPLAINED` are recorded as `IGNORED_OUT_OF_ORDER` without downgrading terminal state. |

