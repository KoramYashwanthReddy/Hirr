# Module 22 — Multi-Provider Failover, Bounce & Complaint Processing, Suppression Lists & Delivery Recovery Architecture

## 1. Architectural Purpose & Scope

Module 22 extends HirrApp's Module 21 Email Delivery Service inside `services/hyrrapp-notification-service` (`com.hyrrapp.notification.delivery`) with four production-grade deliverability and resilience capabilities:

1. **Deterministic Multi-Provider Routing & Safe Failover** (`EmailDeliveryService.executeWithSafeFailover`)
2. **Authenticated, Replay-Protected, Idempotent Provider Webhook Processing & Monotonic State Transitions** (`EmailSuppressionAndRecoveryService.processAuthenticatedWebhook`, `EmailDeliveryWebhookEvent`)
3. **Bounce & Complaint Classification & Privacy-Safe Recipient Suppression List Management** (`EmailRecipientSuppression`, `EmailSuppressionAndRecoveryService.evaluateSuppression`, `unsuppressRecipient`)
4. **Bounded Delivery Recovery with Pre-Retry Suppression & Module 15 Consent Re-Evaluation** (`EmailDeliveryService.attemptSafeDeliveryRecovery`, `EmailSuppressionAndRecoveryService.verifyAndPrepareForRetry`)

---

## 2. End-to-End Delivery, Failover, Suppression & Webhook Flow

```mermaid
flowchart TD
    Req["EmailDeliveryRequest"] --> Val["1. Syntax, Sender, Header & Placeholder Validation"]
    Val -- Invalid --> Rej["REJECTED (Zero Provider Calls)"]
    Val -- Valid --> SuppCheck["2. Pre-Send Suppression Evaluation (Keyed HMAC-SHA256)"]
    SuppCheck -- Active Suppression --> Supp["SUPPRESSED (Zero Provider Calls)"]
    SuppCheck -- Eligible --> Reserve["3. Short DB TX: Reserve SUBMISSION_IN_PROGRESS"]
    Reserve --> Primary["4. Outside DB TX: Primary Provider Submission"]
    Primary -- ACCEPTED / SIMULATED_SANDBOX --> Finalize["6. Short DB TX: Persist Final Delivery Outcome"]
    Primary -- RETRYABLE_FAILURE + safelyFailoverEligible --> FailoverCheck{"Secondary Provider Configured & Failover Enabled?"}
    Primary -- UNKNOWN_OUTCOME or PERMANENT_FAILURE --> Finalize
    FailoverCheck -- Yes --> Secondary["5. Outside DB TX: Secondary Provider Failover"]
    FailoverCheck -- No --> Finalize
    Secondary --> Finalize
    Finalize --> Webhook["7. Async Signed Provider Webhook (DELIVERED / HARD_BOUNCE / SOFT_BOUNCE / COMPLAINT)"]
    Webhook --> Monotonic["8. Verify HMAC + Replay Window + Idempotency + Monotonic State Rank"]
    Monotonic --> UpdateSuppression["9. Update Delivery Record & Activate Recipient Suppression if Applicable"]
```

---

## 3. Service & Database Ownership Boundaries

All Module 22 tables reside exclusively inside `hyrrapp-notification-service`'s dedicated PostgreSQL schema (`hyrrapp_notification_db` on port `5440`), migrated via `V6__module22_suppression_and_delivery_events.sql`:

| Table | Purpose | Key Constraints & Indexes |
| :--- | :--- | :--- |
| `email_recipient_suppressions` | Stores privacy-safe recipient suppressions using keyed HMAC-SHA256 (`recipient_hash`) + `masked_recipient` | `idx_email_supp_hash_status`, `idx_email_supp_tenant_status`, `idx_email_supp_reason` |
| `email_delivery_webhook_events` | Immutable ledger of authenticated provider delivery/bounce/complaint webhooks | `uk_deliv_webhook_prov_evt UNIQUE (provider_id, provider_event_id)` |
| `notification_delivery_records` | Tracks per-attempt submission state, provider ID, provider message ID, and failure codes | `idx_deliv_rec_prov_msg_id` on `provider_message_id` |

