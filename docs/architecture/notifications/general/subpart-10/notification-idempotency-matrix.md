# Notification & Email Microservices — Distributed Idempotency Matrix

## 1. Executive Summary
In distributed architectures, network timeouts, retries, and asynchronous messaging frequently result in duplicate delivery of requests. Without strict idempotency guards, users receive duplicate notification emails, SMS messages, push alerts, or billing receipts.

This document details the **Distributed Idempotency Architecture** implemented across `hyrrapp-notification-service`, `hyrrapp-common`, and monolith modules.

---

## 2. Idempotency Key Scoping & Lifecycle Matrix

| Interaction Type | Idempotency Key Source | Scope Definition | Payload Fingerprinting | In-Progress Lock Strategy | Outcome on Duplicate |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **REST Notification Dispatch** | `Idempotency-Key` header or `CreateNotificationCommand.idempotencyKey` | `TENANT:{tenantId}:USER:{userId}` | Canonical SHA-256 of `{type, recipient, title, content}` | Optimistic record insertion or Redis lease | If matching fingerprint: return cached response (200/201). If conflicting payload: HTTP 409 Conflict. |
| **Email Delivery Engine** | `deliveryId` or message UUID | `DELIVERY:{deliveryId}` | SHA-256 of template context and recipient email | PostgreSQL row-level lock (`SELECT ... FOR UPDATE`) | Bypass SMTP send, return existing delivery status record |
| **Async Domain Event Consumer** | `EventEnvelope.eventId` | `EVENT:{eventType}` | SHA-256 of `EventEnvelope.payload` | `DefaultEventIdempotencyGuard` (60s sliding window) | Skip event processing, acknowledge message to broker |
| **Billing / Subscription Notif** | `Idempotency-Key` header | `ACCOUNT:{billingAccountId}` | `IdempotencyFingerprintService` (SHA-256 JSON) | `IdempotencyEntity` with `IN_PROGRESS` lease | If active: throw `IdempotencyInProgressException`. If finished: replay cached response. |

---

## 3. Idempotency State Machine

```mermaid
stateDiagram-v2
    [*] --> InProgress: First Request with Key K
    InProgress --> Succeeded: Operation Completed Successfully
    InProgress --> Failed: Operation Failed (Retryable or Terminal)
    
    InProgress --> Rejected409: Duplicate Key with Different Payload
    InProgress --> BlockedLease: Concurrent Duplicate Request (Lease Active)
    
    Succeeded --> Replay200: Duplicate Request with Identical Payload
    Failed --> ReattemptAllowed: Retry Allowed if marked Transient Failure
```

### 3.1 Idempotency States (`IdempotencyRecordStatus`)
1. **`IN_PROGRESS`**: The operation lease is currently held by a worker. Any concurrent request arriving with the same idempotency key and scope is rejected with `IdempotencyInProgressException` (HTTP 409 Conflict with `Retry-After: 5`).
2. **`SUCCEEDED`**: The operation has reached finality. Subsequent identical requests do **not** re-execute business logic or send additional emails; they immediately return the cached response payload.
3. **`FAILED`**: The operation encountered an unrecoverable or terminal error. Depending on policy, client may retry with a new key or investigate the logged diagnostic reason.

---

## 4. Conflict Rejection & Fingerprint Verification
To prevent malicious or accidental key collision where a client attempts two completely different operations with the same idempotency key:
- Every request payload is normalized using canonical JSON serialization.
- A SHA-256 hash (`requestFingerprint`) is calculated.
- If a record exists with the same `(scope, idempotencyKey)`:
  - **Identical Fingerprint**: Treated as a safe replay (Idempotency HIT).
  - **Different Fingerprint**: Throws `IdempotencyConflictException` ("Idempotency conflict detected for key: existing fingerprint vs incoming fingerprint").

---

## 5. Event Deduplication Architecture
In `com.hyrrapp.common.event.DefaultEventIdempotencyGuard`:
- Maintains a concurrent deduplication cache backed by `ConcurrentHashMap` (with automatic eviction after TTL) or Redis.
- Checks `eventId` uniqueness. If an event with the same ID arrives twice within the deduplication window (default 60s), the second invocation returns `false`, preventing double processing of notification triggers.

