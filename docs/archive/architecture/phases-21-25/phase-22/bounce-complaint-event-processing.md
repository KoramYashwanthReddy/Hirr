# Module 22 — Bounce and Complaint Event Processing

## 1. Authenticated, Replay-Protected Webhook Ingestion

Provider delivery, bounce, and complaint callbacks are processed by `EmailSuppressionAndRecoveryService.processAuthenticatedWebhook(...)` exposed at `POST /internal/v1/notifications/email-delivery/webhooks`.

Before any delivery record or suppression row is modified, three security and integrity checks are enforced:

1. **Timestamp Replay Window Verification (`X-HirrApp-Webhook-Timestamp`)**:
   - Rejects missing, non-numeric, or stale timestamps whose absolute clock skew exceeds `hyrrapp.email.webhook-max-clock-skew-seconds` (default `300` seconds) with `403 Forbidden`.
2. **HMAC-SHA256 Signature Verification (`X-HirrApp-Webhook-Signature`)**:
   - Computes constant-time `MessageDigest.isEqual` over `HMAC-SHA256(webhookSigningSecret, timestamp + "." + providerId + "." + providerEventId + "." + providerMessageId + "." + eventType)`.
   - Unverified or forged webhooks are rejected with `403 Forbidden` and increment `webhookRejectedSignatureOrReplay`.
3. **Idempotent Event Deduplication (`X-HirrApp-Webhook-Event-Id`)**:
   - Enforced by both application lookup and database unique constraint `uk_deliv_webhook_prov_evt UNIQUE (provider_id, provider_event_id)` on `email_delivery_webhook_events`.
   - Replayed events with the same `(providerId, providerEventId)` return `WebhookProcessingOutcome.DEDUPLICATED` without re-applying state transitions or double-counting soft bounces.

---

## 2. Canonical Event Taxonomy & Monotonic State Transitions

`EmailSubmissionState` assigns an explicit `lifecycleRank` to prevent out-of-order webhook corruption:

| Incoming `CanonicalDeliveryEventType` | Target `EmailSubmissionState` | Lifecycle Rank | Out-of-Order Rule (`canTransitionViaWebhookTo`) | Suppression Effect |
| :--- | :--- | :--- | :--- | :--- |
| `ACCEPTED` | `ACCEPTED` | `60` | Ignored if already in `DEFERRED`, `SOFT_BOUNCED`, `CONFIRMED_DELIVERED`, `HARD_BOUNCED`, or `COMPLAINED` | None |
| `DEFERRED` | `DEFERRED` | `65` | Ignored if already in `CONFIRMED_DELIVERED`, `HARD_BOUNCED`, or `COMPLAINED` | None |
| `SOFT_BOUNCE` | `SOFT_BOUNCED` | `70` | Ignored if already in `CONFIRMED_DELIVERED`, `HARD_BOUNCED`, or `COMPLAINED` | Increments `softBounceCount`; activates suppression when `softBounceCount >= softBounceSuppressionThreshold` (default `3`) |
| `DELIVERED` | `CONFIRMED_DELIVERED` | `80` | Terminal except for a subsequent `COMPLAINT` | None |
| `HARD_BOUNCE` (Recipient mailbox invalid) | `HARD_BOUNCED` | `90` | Terminal; never overwritten by late `ACCEPTED`/`DEFERRED`/`DELIVERED` | Immediately activates `HARD_BOUNCE` suppression |
| `HARD_BOUNCE` (`PROVIDER_CONFIG_REJECTION`) | `PERMANENT_FAILURE` | `45` | Records `INVALID_PROVIDER_CREDENTIALS` on delivery record | **Never suppresses recipient** (protects recipients from provider misconfiguration) |
| `COMPLAINT` | `COMPLAINED` | `100` | Terminal; can supersede `CONFIRMED_DELIVERED` when recipient reports spam after delivery | Immediately activates `SPAM_COMPLAINT` suppression |

