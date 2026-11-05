# Notification End-to-End Workflow Verification (Module 39)

## 1. Overview
This document outlines the end-to-end integration workflows verified across the HirrApp Notification Service, from upstream event ingestion to multi-channel delivery, user interactions, and observability propagation.

## 2. Core Integration Workflows

### 2.1 Workflow 1: End-to-End Notification Ingestion & Delivery
```mermaid
sequenceDiagram
    participant B as Message Broker / Service
    participant S as Notification Service
    participant D as Decision Engine
    participant DB as PostgreSQL
    participant R as Redis Cache
    participant C as Recipient Client

    B->>S: Dispatch Command / Event (with Idempotency Key)
    S->>DB: Check Idempotency Key
    alt Duplicate Key Found
        S-->>B: Return Existing Cached Response
    else New Request
        S->>D: Evaluate Relevance, Priority & Channel
        D-->>S: Decision (e.g. Channel: IN_APP + EMAIL)
        S->>DB: Persist Notification (Lifecycle: PENDING)
        S->>DB: Advance State -> PROCESSING -> COMPLETED
        S->>R: Invalidate Unread Count Cache (notif:unread:{userId})
        S->>C: Emit Real-time SSE / WebSocket Update
    end
```

### 2.2 Workflow 2: Quiet Hours Deferral
1. Recipient configures quiet hours (e.g. `22:00` to `08:00`) in their local timezone.
2. An optional notification (e.g. `INTERVIEW_REMINDER`) is dispatched during the active window.
3. `NotificationDecisionEngine` invokes `QuietHoursEvaluationService`, detects the quiet hours condition, and defers delivery with outcome `ELIGIBLE_DEFERRED` and reason `DEFERRED_QUIET_HOURS`.
4. Mandatory security notifications bypass quiet hours and are delivered immediately.

### 2.3 Workflow 3: Subscription Entitlement Sync & Channel Gating
1. Upstream billing service issues `SUBSCRIPTION_TIER_CHANGED` event for company tier downgrade (e.g. `ENTERPRISE` -> `STANDARD`).
2. `SubscriptionLifecycleEventProcessor` validates event monotonic version and updates `CompanySubscriptionProjection`.
3. Subsequent notification requests requesting premium channels (e.g. `SMS`, `CUSTOM_TEMPLATES`) are evaluated against local projection.
4. Channel selector suppresses SMS due to `CHANNEL_NOT_ENTITLED` and falls back to allowed channels (such as `EMAIL` or `IN_APP`).

### 2.4 Workflow 4: Real-Time SSE Ticket Lifecycle
1. Authenticated user requests a short-lived stream ticket (`POST /api/notifications/stream-ticket`).
2. Service generates a cryptographic UUID ticket with a 60-second TTL stored in cache/state.
3. Client opens SSE connection (`GET /api/notifications/stream?ticket={ticket}`).
4. Service validates ticket, establishes the persistent event stream, and immediately invalidates the ticket to prevent replay.

### 2.5 Workflow 5: Disaster Recovery Circuit Breaker Gating
1. SRE operator transitions recovery mode to `DISPATCH_PAUSED` during database maintenance or failover.
2. `NotificationRecoveryStateService` activates dispatch gating.
3. Inbound creation commands are rejected with `503 Service Unavailable` or held in transactional inbox buffers.
4. Post-restoration reconciliation validates completed delivery records against pending deliveries, preventing duplicate transmissions.

