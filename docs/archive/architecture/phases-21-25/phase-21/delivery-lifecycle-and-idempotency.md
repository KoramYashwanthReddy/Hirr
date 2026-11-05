# Module 21 — Delivery Lifecycle, Transactions & Idempotency

## 1. Truthful Submission State Model (`EmailSubmissionState`)

Implemented in [`EmailSubmissionState`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailSubmissionState.java):
- `REQUEST_RECEIVED` -> `VALIDATED` -> `SUBMISSION_IN_PROGRESS`
- `ACCEPTED`: SMTP provider accepted the message (`250 OK`). Mapped to `NotificationDeliveryRecord.DeliveryStatus.SENT` (never conflated with `CONFIRMED_DELIVERED`).
- `SIMULATED_SANDBOX`: Local sandbox capture when `hyrrapp.email.enabled=false`.
- `REJECTED`: Blocked by pre-submission validation or security rules.
- `RETRYABLE_FAILURE`: Transient 4xx provider error, rate limit (`421`/`429`), or pre-transmission connection timeout (`safelyRetryable = true`).
- `PERMANENT_FAILURE`: 5xx provider rejection, invalid credentials (`535`), or TLS failure (`safelyRetryable = false`).
- `UNKNOWN_OUTCOME`: Read/socket timeout occurring **after** message transmission began (`safelyRetryable = false`).
- `CONFIRMED_DELIVERED`: Reserved for verified downstream delivery confirmation.

---

## 2. Non-Blocking Database Transaction Boundaries

[`EmailDeliveryService.submitDelivery(...)`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailDeliveryService.java#L63-L162) never holds a database transaction open across external network I/O:
1. **Short Transaction 1 (`reserveOrDeduplicate`)**: Checks `idempotencyKey` and `payloadSha256`, and commits the delivery record in `SUBMISSION_IN_PROGRESS`.
2. **Outside Transaction (`providerAdapter.submit`)**: Performs SMTP/provider I/O with bounded connection and read timeouts (`5000ms`).
3. **Short Transaction 2 (`finalizeDeliveryRecord`)**: Commits the observed `submissionState`, `providerMessageId`, `errorCode`, and timestamps.

---

## 3. Idempotency, Payload Mismatch Detection & Ambiguous Timeout Protection

- **Payload Digest**: `SHA-256(normalizedRecipient + "|" + subject + "|" + htmlBody)` stored in `notification_delivery_records.payload_sha256`.
- **Duplicate Replay**: Re-submitting the same `idempotencyKey` with identical `payloadSha256` when state is `ACCEPTED`, `SIMULATED_SANDBOX`, `CONFIRMED_DELIVERED`, or `UNKNOWN_OUTCOME` returns `deduplicated = true` without contacting the provider.
- **Payload Conflict**: Re-submitting the same `idempotencyKey` with a different recipient, subject, or HTML body returns `REJECTED` with `PAYLOAD_MISMATCH_IDEMPOTENCY_CONFLICT`.
- **Ambiguous Timeout (`UNKNOWN_OUTCOME`)**: When a read timeout occurs after payload transmission, the record is marked `UNKNOWN_OUTCOME` (`safelyRetryable = false`) and automatic retries are blocked to prevent duplicate emails.

