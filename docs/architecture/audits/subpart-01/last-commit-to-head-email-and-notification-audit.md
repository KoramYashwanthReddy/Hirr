# Report 6 — Email and Notification Audit

**Document ID:** HIRR-AUDIT-NOTIF-06  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Template Studio, Design System, Multi-Provider Failover, Quiet Hours & Realtime Delivery  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** Notification Platform Architect & Senior Email Engineer  

---

## 1. Email Design System & Template Studio (Modules 18 & 19)

### 1.1 Responsive Email Design Tokens
The email rendering engine (`EmailDesignTokens` & `EmailDesignSystemController`) adheres to modern HTML email standards:
- **Client Compatibility:** Compatible with Outlook, Gmail (iOS/Android/Web), Apple Mail, and Yahoo Mail.
- **CSS Inlining:** Inlines CSS styles using standard inline CSS properties to prevent stripping by webmail clients.
- **Design Tokens:** Centralized color palettes (Primary Brand, Warning, Danger, Neutral), responsive typography, and mobile-first tables.

### 1.2 Super-Admin Template Studio & Versioning
- **Entities:** `EmailStudioTemplate` (master template descriptor) and `EmailStudioTemplateVersion` (immutable version records).
- **Drafting & Publishing:** Templates transition through lifecycle states: `DRAFT` -> `STAGED` -> `PUBLISHED` -> `ARCHIVED`.
- **Variable Contracts:** Each template defines required and optional dynamic variables (e.g. `{{candidateName}}`, `{{jobTitle}}`, `{{actionUrl}}`). The rendering engine rejects render requests with missing required variables.
- **Audit Log:** Version activations, rollbacks, and modifications record immutable entries in `EmailStudioAuditEvent`.

---

## 2. Multi-Provider Failover & Circuit Breakers (Module 22)

### 2.1 Provider Architecture
`EmailDeliveryService` implements dynamic provider selection and cascading failover:
```
                       [Incoming Email Request]
                                   │
                                   ▼
                       [Suppression List Check]
                                   │
                           Passed? ├──▶ Suppressed? ──▶ State: SUPPRESSED
                                   ▼
                    [Primary Provider: SMTP Relay]
                                   │
                        Success? ──┼──▶ State: DELIVERED
                                   ▼ Failure
                   [Secondary Provider: SendGrid API]
                                   │
                        Success? ──┼──▶ State: DELIVERED
                                   ▼ Failure
                    [Fallback: Mock / Dead-Letter]
```

### 2.2 Bounce & Complaint Ingestion (Webhooks)
- Ingests provider bounce/complaint webhooks via `EmailDeliveryWebhookEventController`.
- **Hard Bounces (`5xx`)**: Immediately creates an entry in `EmailRecipientSuppression` with suppression reason `HARD_BOUNCE`. Future dispatches to this address are suppressed.
- **Soft Bounces (`4xx`)**: Records delivery failure and increments retry counter up to 3 attempts.
- **Spam Complaints**: Immediately suppresses recipient and marks user communication preferences as opted out of marketing channels.

---

## 3. Quiet Hours & Notification Aggregation (Module 23)

### 3.1 User Quiet Hours Engine
- Stored on `NotificationPreference`: `quietHoursEnabled`, `quietHoursStart` (e.g. `22:00`), `quietHoursEnd` (e.g. `08:00`), and `timezone` (e.g. `America/Los_Angeles`).
- **Evaluation:** Evaluated at the exact moment of dispatch against the recipient's local time.
- **Bypass Rule:** Notifications flagged with `priority = CRITICAL` (security verification, password resets) or `isTransactional = true` bypass quiet hours. Non-critical notifications are held until quiet hours conclude or rolled into the scheduled digest.

### 3.2 Notification Digest Service
- Combines multiple notifications into a single summary email.
- Supports `DAILY` (sent at user-specified time, default 09:00 local time) and `WEEKLY` digests (default Monday 09:00).
- Digest emails render aggregated notification cards grouped by category (Applications, Messages, Interviews, System).

---

## 4. Real-Time Delivery: SSE & Browser Web Push (Module 25)

### 4.1 Server-Sent Events (SSE)
- **Endpoint:** `GET /api/notifications/stream?ticket={ephemeralTicket}`.
- **Heartbeats:** Dispatches periodic SSE comment heartbeats (`: ping`) every 30 seconds to prevent reverse proxy connection timeouts (AWS ALB, Nginx).
- **Reconnection & Replay:** Supports `Last-Event-ID` header. Reconnecting clients receive undelivered notifications created since their last acknowledged ID.

### 4.2 Browser Web Push
- **VAPID Keys:** Generates and validates standard VAPID public/private key pairs.
- **Subscription Management:** `POST /api/notifications/push/subscribe` stores browser endpoint, `p256dh` key, and `auth` secret in `BrowserPushSubscription`.
- **Pruning:** Automatically deletes subscription records when the push service returns HTTP 404 Not Found or HTTP 410 Gone.
