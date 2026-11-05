# Notification Event & Delivery Recovery Architecture

## 1. The Challenge of In-Flight Delivery Recovery

When a microservice fails or a database is restored from a backup point $T_{restore}$, messages that were in transit present critical operational risks:
1. **Duplicate Email Sends**: If a notification was dispatched to an external provider (SES, SendGrid) before the crash, but the database backup does not reflect the completed state, an naive replay will re-send the email, confusing users and violating SLAs.
2. **Notification Storms**: If thousands of notifications accumulated in `PROCESSING` or `PENDING` suddenly trigger upon restart, downstream email providers may rate-limit or suspend the service.
3. **Out-of-Order Message Processing**: Events replayed out of order could overwrite newer entity states.

```mermaid
sequenceDiagram
    participant DB as Restored Database
    participant Rec as Reconciliation Engine
    participant Audit as Delivery Record Log
    participant Mail as External Mail Provider

    Note over DB,Rec: DB restored to Point-in-Time T
    Rec->>DB: Query notifications in PROCESSING / PENDING
    loop For Each Candidate
        Rec->>Audit: Check idempotency_key in delivery_records
        alt Delivery Record Found & DELIVERED / SENT
            Rec->>DB: Transition status to COMPLETED (duplicate prevented)
        else Delivery Record Found & FAILED
            Rec->>DB: Transition status to FAILED
        else Stale > Threshold (e.g. 15 min) without Record
            Rec->>DB: Transition status to FAILED (prevent email storm)
        else Fresh PENDING & Within TTL
            Rec->>DB: Retain in PENDING for orderly dispatch
        end
    end
    Note over Rec,Mail: Zero duplicate emails dispatched!
```

---

## 2. In-Flight Delivery Reconciliation Rules

The `NotificationDeliveryReconciliationService` evaluates every in-flight candidate using deterministic rules:

### Rule 1: Expiration Gate
- **Condition**: `expiresAt != null && expiresAt < now`
- **Action**: Transition status to `EXPIRED`.
- **Rationale**: Time-sensitive alerts (e.g., OTP codes, ephemeral interview reminders) whose deadline has passed are invalid and must not be delivered.

### Rule 2: Delivery Record Confirmation (Deduplication)
- **Condition**: A matching `notification_delivery_records` entry exists with status `DELIVERED` or `SENT` for the candidate's `idempotency_key`.
- **Action**: Transition status to `COMPLETED` with audit reason: *"Reconciled post-recovery: delivery confirmed in delivery records, duplicate dispatch prevented"*.
- **Rationale**: Proves that the provider has already received and transmitted the message. Re-sending is strictly prevented.

### Rule 3: Known Failure Mirroring
- **Condition**: A matching delivery record exists with status `FAILED` or `SUPPRESSED`.
- **Action**: Transition status to `FAILED`.
- **Rationale**: Aligns notification status with historical delivery attempt truth.

### Rule 4: Stale Processing Cancellation (Storm Prevention)
- **Condition**: Notification is in `PROCESSING` status, updated before the stale threshold (e.g. > 15 minutes ago), and has no delivery confirmation.
- **Action**: Transition status to `FAILED` with audit reason: *"Reconciled post-recovery: stale in-flight processing state without confirmation, marked FAILED to prevent duplicate dispatch or email storm"*.
- **Rationale**: Unconfirmed in-flight notifications from before the outage could create bursts. Operators can manually retry specific messages via the Admin Console if necessary.

### Rule 5: Fresh Pending Retention
- **Condition**: Notification is in `PENDING` status, created recently, and within its TTL.
- **Action**: Retain in `PENDING` for standard orderly processing once the recovery mode transitions back to `NORMAL`.

---

## 3. Consumer Inbox State Synchronization

Upstream event consumers use the `notification_consumer_inbox` table to maintain idempotent delivery from RabbitMQ / Kafka / internal event buses:
- **Unique Constraint**: `uk_notif_inbox_event_consumer (event_id, consumer_name)`
- **During Recovery**: If upstream messages are redelivered by the message broker, the consumer inbox rejects duplicates via unique key collisions and returns an immediate ACK.
- **Audit Logging**: All duplicate arrivals increment the `notification.duplicate.events` observability counter.

