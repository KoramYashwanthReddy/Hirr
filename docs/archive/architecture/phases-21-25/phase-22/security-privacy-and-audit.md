# Module 22 — Security, Privacy, and Audit Controls

## 1. Webhook Authentication & Replay Protection

- **HMAC-SHA256 Signature Verification**: `EmailSuppressionAndRecoveryService.processAuthenticatedWebhook` computes the expected HMAC-SHA256 digest over `timestamp + "." + providerId + "." + providerEventId + "." + providerMessageId + "." + eventType` using `hyrrapp.email.webhook-signing-secret` and compares it in constant time via `MessageDigest.isEqual`.
- **Replay Window Enforcement**: Webhooks missing `X-HirrApp-Webhook-Timestamp` or outside `hyrrapp.email.webhook-max-clock-skew-seconds` (`300s`) are rejected with `403 Forbidden` before any database state mutation.
- **Internal Service Boundary**: `/internal/v1/notifications/email-delivery/webhooks` and `/internal/v1/notifications/email-delivery/{id}/recover` are additionally protected by `InternalServiceSecurityFilter` (`X-Internal-Service-Key`).

---

## 2. Recipient Privacy & Secret Redaction

- **Zero Raw Email Persistence in Suppression Lists**: `email_recipient_suppressions` stores only `recipient_hash` (keyed HMAC-SHA256 hex digest of the normalized lowercased email) and `masked_recipient` (e.g. `n***x@hyrrapp.com`).
- **Diagnostic Sanitization**: All provider bounce/complaint diagnostic strings pass through `NotificationConsentPolicyEvaluator.sanitizeSensitiveContent(...)` and `JakartaSmtpEmailProviderAdapter.redactSecrets(...)` before persistence or API exposure.
- **Bounded-Cardinality Metrics**: All operational counters in `EmailDeliveryService` and `EmailSuppressionAndRecoveryService` (`suppressedRequests`, `failoverAttempts`, `failoverSuccesses`, `webhookProcessed`, `webhookDeduplicated`, `webhookOutOfOrderIgnored`, `webhookRejectedSignatureOrReplay`, `hardBouncesRecorded`, `softBouncesRecorded`, `complaintsRecorded`, `suppressionBlocks`, `manualUnsuppressions`) are scalar `AtomicLong` counters with zero recipient email or user-ID labels.

---

## 3. Immutable Unsuppression & Event Audit Trail

- Every processed, deduplicated, out-of-order, or unmatched webhook event is recorded in `email_delivery_webhook_events` with `provider_id`, `provider_event_id`, `provider_message_id`, `delivery_record_id`, `event_type`, `processing_outcome`, `provider_timestamp`, and `correlation_id`.
- Super Admin unsuppression (`POST /api/v1/admin/notification-deliveries/suppressions/{id}/unsuppress`) requires `ROLE_SUPER_ADMIN` / `ROLE_SUPERADMIN`, `confirmed = true`, and a non-empty `reason` (`>= 5` chars), preserving the original `reason`, `bounce_category`, `source_event_id`, and `created_at` alongside `unsuppressed_by`, `unsuppressed_reason`, and `unsuppressed_at`.

