# Module 23: Email Delivery & Resilient Retry Pipeline

## 1. Delivery Pipeline Overview

The delivery subsystem manages the asynchronous transmission of invoice notifications to customers following finalization.

### Delivery Channels
- `EMAIL_LINK`: Default enterprise mode. Sends an email with an authenticated, secure download button directing the customer to their HirrApp Invoice Center.
- `EMAIL_ATTACHMENT`: Sends an email with the PDF attached (subject to attachment size limit configurations).

### Trigger Types
- `AUTOMATIC`: System-orchestrated upon invoice finalization (`InvoiceStatus.PAID` or `FINALIZED`). Deduplicated with stable keys.
- `MANUAL_RESEND`: Explicit customer self-service or admin operational resend.

---

## 2. Idempotency & Deduplication

To prevent duplicate deliveries from distributed webhook events or retry storms:
1. Every delivery record has an `idempotency_key` constraint:
   - Automatic: `INV_DELIV_AUTO_{invoiceId}_{documentId}`
   - Customer Resend: `INV_DELIV_RESEND_{invoiceId}_{timestamp}`
2. Before queueing a new delivery, `InvoiceDocumentDeliveryService` queries `findByIdempotencyKey(key)`. If a delivery record already exists, it is returned without duplicate mail dispatch.

---

## 3. Failure Classification & Bounded Exponential Retries

Delivery failures are intercepted and categorized:

| Classification | Condition | Policy |
| :--- | :--- | :--- |
| `NONE` | Mail server accepts message | Mark `SENT`, clear retry timestamp |
| `TRANSIENT_NETWORK` | Socket timeout, connection refused, 421/450 SMTP error | Schedule retry with exponential backoff |
| `INVALID_RECIPIENT` | Malformed email syntax, unknown mailbox | Mark `FAILED` permanently; no retries |
| `TEMPLATE_ERROR` | Missing Thymeleaf variables or parse error | Mark `FAILED` permanently; alert operations |
| `STORAGE_UNAVAILABLE` | File missing or I/O error retrieving PDF | Mark `RETRY_PENDING`; retry after storage recovery |
| `RATE_LIMIT_EXCEEDED` | Upstream provider 429 response | Exponential backoff retry |

### Backoff Formula
For attempt $n \in \{1, 2, 3\}$:
$$\text{delayMinutes} = \min(60, 5 \times 2^{n - 1})$$
- Attempt 1 failure: retry in 5 minutes
- Attempt 2 failure: retry in 10 minutes
- Attempt 3 failure: retry in 20 minutes
- After 3 attempts: transitions to permanent `FAILED` status and writes an audit log.

---

## 4. Background Retry Scheduler

`InvoiceDeliveryScheduler` executes periodically (default: every 30 seconds):
1. Queries `billing_invoice_deliveries` for records where:
   - `delivery_status = 'RETRY_PENDING'`
   - `next_attempt_at <= NOW()`
2. Processes them up to configured batch limit (50 per cycle).
3. Executes `processDeliveryAttempt(id)` under isolation.

---

## 5. Rate Limiting on Customer Resends

To prevent email spamming or system abuse:
- Non-admin customers are limited to a maximum of **3 manual resend requests per hour per invoice**.
- If a customer exceeds 3 requests in the trailing 60 minutes, a `400 Bad Request` (`BadRequestException`) is returned:
  `"Rate limit exceeded: maximum 3 invoice resend requests permitted per hour."`
- Super Admins are exempt from this rate limit when executing operational resends.
