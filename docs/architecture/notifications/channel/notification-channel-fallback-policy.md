# Notification Channel Fallback Policy Architecture

## 1. Executive Summary

This document specifies the channel fallback rules, failover routing, and duplicate prevention policies for the HirrApp Notification and Email Microservices architecture, implemented as part of **Module 31**. Channel fallback guarantees delivery reliability across ephemeral and durable notification transports while safeguarding recipients against duplicate deliveries and partial failures.

---

## 2. Permitted Fallback Paths

HirrApp enforces explicit, deterministic fallback routes:

```
┌─────────────────┐       Fallback       ┌─────────────────┐
│ WebSocket / SSE │ ───────────────────> │ In-App Inbox    │
│ (Real-time Ephemeral)                  │ (Durable Storage)│
└─────────────────┘                      └─────────────────┘
         │                                        │
         │ Fallback                               │ Fallback
         ▼                                        ▼
┌─────────────────┐       Fallback       ┌─────────────────┐
│ Email Channel   │ ───────────────────> │ In-App Inbox    │
│ (Asynchronous)  │                      │ (Durable Storage)│
└─────────────────┘                      └─────────────────┘
         │
         │ Fallback (When email suppressed or bounced)
         ▼
┌─────────────────┐
│ Outbound Webhook│ (Enterprise tenants only)
└─────────────────┘
```

### Fallback Matrix

| Primary Target Channel | Failure / Suppression Condition | Approved Fallback Channel | Rationale & SLA |
| :--- | :--- | :--- | :--- |
| **`WEBSOCKET`** | Recipient not connected / Socket disconnect | **`IN_APP`** | Guarantees durable storage so recipient can view alert upon subsequent login. |
| **`EMAIL`** | Email suppressed (hard bounce / spam complaint) | **`IN_APP`** | Avoids provider reputation penalty while ensuring recipient receives message. |
| **`WEBHOOK`** | Endpoint timeout / 5xx error / Ineligible | **`IN_APP`** | Preserves audit trail in tenant notification center. |
| **`SMS`** | Missing phone / Carrier reject / Quiet hours | **`IN_APP`** or **`EMAIL`** | Shifts to less intrusive or durable channel. |

---

## 3. Fallback Activation Rules & Deduplication Safeguards

### 3.1 Idempotency Across Fallback Transports
When a fallback channel is activated:
1. The dispatch context inherits the original `idempotencyKey` appended with the target channel identifier (e.g., `${idempotencyKey}:FALLBACK_IN_APP`).
2. This ensures that even under parallel dispatch attempts, duplicate records are prevented at the database constraint level.

### 3.2 Dual-Dispatch Prevention
- If the primary channel succeeds (e.g., WebSocket message acknowledged by client), fallback execution is skipped.
- For high-priority notifications requesting `WEBSOCKET`, `IN_APP` is simultaneously activated with reason `FALLBACK_CHANNEL_ACTIVATED` to guarantee persistence regardless of browser tab termination.

### 3.3 Suppression Propagation
- If an email address is listed in the `EmailRecipientSuppression` repository due to a hard bounce or complaint:
  - `EMAIL` is excluded with reason code `SUPPRESSED_BOUNCE_OR_COMPLAINT`.
  - Fallback to `IN_APP` is immediately activated with reason code `FALLBACK_CHANNEL_ACTIVATED`.
  - No SMTP transport attempt is initiated.

---

## 4. Partial Delivery Failure Handling

When a multi-channel notification experiences partial delivery:
1. Delivered channels are recorded as `SENT` / `DELIVERED`.
2. Failed channels are evaluated against the fallback policy:
   - If an approved fallback channel exists and has not yet been dispatched, a fallback delivery task is enqueued.
   - If no fallback is permitted or the fallback also fails, the channel status is recorded as `FAILED` with diagnostic reason codes.
3. The overall notification lifecycle state transitions to `PARTIALLY_DELIVERED` or `FAILED` per Module 10 and Module 27 contracts.

