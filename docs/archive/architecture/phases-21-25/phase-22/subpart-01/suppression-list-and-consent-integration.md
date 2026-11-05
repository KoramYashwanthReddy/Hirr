# Module 22 — Suppression List and Consent Integration

## 1. Suppression List Model (`email_recipient_suppressions`)

`EmailRecipientSuppression` enforces recipient deliverability protection across three scopes (`GLOBAL`, `TENANT`, `PURPOSE`) and five reasons (`HARD_BOUNCE`, `SPAM_COMPLAINT`, `SOFT_BOUNCE_THRESHOLD_EXCEEDED`, `MANUAL_ADMIN`, `CONSENT_WITHDRAWN`).

- **Privacy-Safe Storage**: Raw recipient email addresses are **never** stored in `email_recipient_suppressions`. Instead, the service normalizes the address (`trim().toLowerCase(Locale.ROOT)`) and stores:
  - `recipient_hash`: 64-character hex HMAC-SHA256 digest using `hyrrapp.email.recipient-hmac-secret`
  - `masked_recipient`: masked display string (e.g. `n***x@hyrrapp.com`)
- **Pre-Send Enforcement**: `EmailDeliveryService.submitDelivery` calls `suppressionAndRecoveryService.evaluateSuppression(...)` before reserving an outbound attempt or contacting any provider. Suppressed requests are recorded as `EmailSubmissionState.SUPPRESSED` (`NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED`) with `attemptCount = 0`.
- **Fail-Closed Outage Behavior**: If the suppression store is unavailable during `evaluateSuppression`, optional and general communications fail closed with `SUPPRESSION_STORE_UNAVAILABLE_FAIL_CLOSED`, while `ESSENTIAL_SECURITY_AND_COMPLIANCE` communications follow controlled fallback rules.

---

## 2. Distinction Between Suppression and Module 15/17 Consent

| Dimension | Module 15/17 Consent & Policy | Module 22 Recipient Suppression List |
| :--- | :--- | :--- |
| **Primary Trigger** | User preference toggle (`NotificationPreference`) or admin policy (`NotificationPolicy`) | Provider hard bounce (`550 5.1.1`), ISP spam complaint (`COMPLAINT`), repeated soft bounces (`>= 3`), or manual admin block |
| **Essential Security Emails** | Allowed even when optional categories are opted out | Blocked if mailbox is permanently invalid (`HARD_BOUNCE`) to protect sender domain reputation |
| **Automatic Expiration** | Instantaneous when user re-enables preference | Hard-bounce and spam-complaint suppressions **never** auto-expire by time passage |
| **Pre-Retry Re-Evaluation** | `verifyAndPrepareForRetry` re-runs `consentPolicyEvaluator.evaluateForRetry(userId, notification)` | `verifyAndPrepareForRetry` re-runs `evaluateSuppression(recipientEmail, tenantId, emailType)` |

---

## 3. Controlled Super Admin Unsuppression Workflow

Endpoint: `POST /api/v1/admin/notification-deliveries/suppressions/{id}/unsuppress` (`@PreAuthorize("hasAnyRole('SUPERADMIN', 'SUPER_ADMIN')")`)

1. Requires `confirmed = true` (`IllegalArgumentException` if false).
2. Requires a non-empty audit `reason` of at least 5 characters (`IllegalArgumentException` if missing/short).
3. Enforces tenant isolation (`AccessDeniedException` if a tenant-scoped caller attempts cross-tenant unsuppression).
4. Preserves the original `reason`, `bounceCategory`, `providerId`, `sourceEventId`, and `createdAt` on the row while setting `status = UNSUPPRESSED`, `unsuppressedBy`, `unsuppressedReason`, and `unsuppressedAt`.

