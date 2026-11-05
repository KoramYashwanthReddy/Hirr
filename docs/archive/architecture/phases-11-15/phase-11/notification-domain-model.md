# Module 11 — Canonical Notification Domain Model & Lifecycle

## 1. Overview

This document details the canonical domain entities, value objects, fields, nullability rules, concurrency controls, and lifecycle state transitions governing HirrApp's Notification Service.

---

## 2. Canonical Domain Model

The primary entity is `com.hyrrapp.notification.entity.Notification`.

### 2.1 Entity Field Definitions

| Field | Data Type | Nullable | Default | Description |
| :--- | :--- | :---: | :---: | :--- |
| `id` | `Long` (BIGINT) | No | Auto (IDENTITY) | Stable surrogate primary key identifier. |
| `tenantId` | `Long` (BIGINT) | Yes | `null` | Multi-tenant company identifier scope. `null` if platform-wide notification. |
| `userId` | `Long` (BIGINT) | No | — | Authoritative identifier of the intended recipient user (references identity service). |
| `userEmail` | `String` (VARCHAR 255) | Yes | `null` | Snapshot email address of the recipient at notification creation time. |
| `type` | `NotificationType` (VARCHAR 50) | No | — | Business classification category (e.g. `APPLICATION_STATUS_CHANGED`, `INTERVIEW_CREATED`). |
| `channel` | `NotificationChannel` (VARCHAR 50)| No | `IN_APP` | Intended primary delivery channel (`IN_APP`, `EMAIL`, `WEBSOCKET`, `WEBHOOK`, `SMS`, `PUSH`). |
| `lifecycleStatus` | `NotificationLifecycleStatus` | No | `ACCEPTED` | Lifecycle state machine status (`ACCEPTED`, `PENDING`, `PROCESSING`, `COMPLETED`, `FAILED`, `CANCELLED`, `EXPIRED`). |
| `title` | `String` (VARCHAR 200) | No | — | Brief user-facing summary or subject line. |
| `message` | `String` (VARCHAR 2000) | No | — | Full notification body text or markdown content. |
| `status` | `NotificationStatus` (VARCHAR 20) | No | `UNREAD` | User inbox read status (`UNREAD`, `READ`). Decoupled from lifecycleStatus. |
| `relatedResourceType` | `RelatedResourceType` (VARCHAR 50)| Yes | `null` | Aggregate domain entity type (e.g. `APPLICATION`, `INTERVIEW`, `COMPANY`). |
| `relatedResourceId` | `Long` (BIGINT) | Yes | `null` | Identifier of the referenced aggregate resource. |
| `idempotencyKey` | `String` (VARCHAR 255) | Yes | `null` | Unique constraint key preventing duplicate notification creation. |
| `sourceEventId` | `String` (VARCHAR 128) | Yes | `null` | Identifier of the originating domain event from `EventEnvelope.eventId`. |
| `correlationId` | `String` (VARCHAR 64) | Yes | `null` | Distributed trace correlation identifier propagated from request or event. |
| `expiresAt` | `LocalDateTime` (TIMESTAMP) | Yes | `null` | Optional deadline after which the notification is considered expired and non-deliverable. |
| `createdAt` | `LocalDateTime` (TIMESTAMP) | No | `NOW()` | Timestamp when the notification command was accepted and persisted. |
| `readAt` | `LocalDateTime` (TIMESTAMP) | Yes | `null` | Timestamp when the recipient user marked the notification as `READ`. |
| `updatedAt` | `LocalDateTime` (TIMESTAMP) | No | `NOW()` | Timestamp of the last state transition or field update. |
| `version` | `Long` (BIGINT) | No | `0` | Optimistic locking concurrency version token (`@Version`). |

---

## 3. Lifecycle State Machine & State Transitions

```mermaid
stateDiagram-v2
    [*] --> ACCEPTED: Command Validated & Saved

    ACCEPTED --> PENDING: Queued in Channel Dispatcher / Deferred
    ACCEPTED --> PROCESSING: Direct Immediate Dispatch
    ACCEPTED --> CANCELLED: Explicit Domain Cancellation
    ACCEPTED --> EXPIRED: TTL Elapsed Before Dispatch
    ACCEPTED --> FAILED: Pre-dispatch Evaluation Failure

    PENDING --> PROCESSING: Picked up by Delivery Worker
    PENDING --> CANCELLED: Cancelled While Queued
    PENDING --> EXPIRED: TTL Elapsed While Queued
    PENDING --> FAILED: Dispatcher Queue Error

    PROCESSING --> COMPLETED: Dispatch Acknowledged on Channels
    PROCESSING --> FAILED: Unrecoverable Delivery Failure
    PROCESSING --> PENDING: Transient Failure -> Queued for Retry
    PROCESSING --> EXPIRED: TTL Elapsed During In-Flight Retries

    COMPLETED --> [*]: Terminal (Retained in Inbox)
    FAILED --> [*]: Terminal (Logged for Diagnostics)
    CANCELLED --> [*]: Terminal (Suppressed)
    EXPIRED --> [*]: Terminal (Purged / Inactive)
```

### 3.1 Transition Rules Table

| Current State | Permitted Target States | Forbidden Transitions | Transition Reason / Trigger |
| :--- | :--- | :--- | :--- |
| **`ACCEPTED`** | `PENDING`, `PROCESSING`, `CANCELLED`, `EXPIRED`, `FAILED` | `COMPLETED` | Initial state. Cannot skip directly to `COMPLETED` without processing. |
| **`PENDING`** | `PROCESSING`, `CANCELLED`, `EXPIRED`, `FAILED` | `ACCEPTED`, `COMPLETED` | Notification is waiting for scheduled dispatch or worker pickup. |
| **`PROCESSING`** | `COMPLETED`, `FAILED`, `PENDING`, `EXPIRED` | `ACCEPTED`, `CANCELLED` | Active channel execution. May return to `PENDING` for backoff retry. |
| **`COMPLETED`** | *None (Terminal)* | All | Terminal success. Re-queueing or transitioning is prohibited. |
| **`FAILED`** | *None (Terminal)* | All | Terminal failure. Requires fresh command if retried by client. |
| **`CANCELLED`** | *None (Terminal)* | All | Terminal cancellation. Cannot be un-cancelled. |
| **`EXPIRED`** | *None (Terminal)* | All | Terminal expiration. Deadline has elapsed. |

### 3.2 Transition Enforcement Implementation
Lifecycle transitions are strictly evaluated by `NotificationLifecycleManager`:
```java
if (!canTransition(current, targetStatus)) {
    throw new InvalidNotificationLifecycleTransitionException(
        notification.getId(), current, targetStatus, reason
    );
}
```

---

## 4. Privacy & Data Minimization Decisions

1. **No Sensitive PII in Notifications**: Notifications avoid storing sensitive candidate data (e.g. full resumes, salary expectations, bank account numbers). Only functional summary text and resource references (`relatedResourceId`) are recorded.
2. **Credential Sanitization**: Passwords, auth tokens, session cookies, and API secrets are strictly excluded from notification payloads.
3. **HTML Sanitization**: All content dispatched to the `EMAIL` channel undergoes strict HTML escaping via `EmailNotificationService.escapeHtml()` to eliminate XSS injection vectors.

