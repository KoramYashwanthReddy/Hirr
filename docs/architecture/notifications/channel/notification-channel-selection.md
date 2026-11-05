# Notification Channel Selection Architecture

## 1. Executive Summary

This document specifies the channel selection rules and algorithm for the HirrApp Notification and Email Microservices architecture, implemented as part of **Module 31**. The channel selection layer evaluates all eligible delivery channels (`IN_APP`, `EMAIL`, `WEBSOCKET`, `WEBHOOK`, `SMS`, `PUSH`) against technical prerequisites, transport health, subscription entitlements, recipient preferences, and quiet hours.

---

## 2. Supported Channels and Technical Prerequisites

| Delivery Channel | Technical Destination Prerequisite | Feature Catalog Requirement | Transport Status Check |
| :--- | :--- | :--- | :--- |
| **`IN_APP`** | `recipientId != null` | `NotificationFeatureCatalog.isChannelSupported` | Always available (in-memory/PostgreSQL repository) |
| **`EMAIL`** | Valid recipient email address | `NotificationFeatureCatalog.isChannelSupported` | Verified via `EmailSuppressionRepository` (bounce/complaint check) |
| **`WEBSOCKET`** | Active user session / `recipientId != null` | `NotificationFeatureCatalog.isChannelSupported` | WebSocket STOMP broker availability |
| **`WEBHOOK`** | Valid HTTPS webhook URL | `ENTERPRISE_WEBHOOK` feature entitlement | Webhook egress client readiness |
| **`SMS`** | Valid E.164 phone number | SMS feature entitlement | SMS provider connection |
| **`PUSH`** | Valid mobile/web push device token | Mobile push feature entitlement | FCM/APNs push credentials |

---

## 3. Channel Selection Evaluation Sequence

The channel selection algorithm processes candidates through a rigorous sequential pipeline:

```
[ Candidate Channels: (Requested Channel or Default Set) ]
                           │
                           ▼
              ┌─────────────────────────┐
              │ 1. Catalog Support      │ ── (Unsupported) ──> Ineligible
              └─────────────────────────┘
                           │
                           ▼
              ┌─────────────────────────┐
              │ 2. Technical Prerequisites│ ── (Missing Dest) ─> Ineligible
              └─────────────────────────┘
                           │
                           ▼
              ┌─────────────────────────┐
              │ 3. Subscription Entitlements │ (Entitlement Missing) ──> Ineligible
              └─────────────────────────┘
                           │
                           ▼
              ┌─────────────────────────┐
              │ 4. Recipient Preferences│ ── (User Opted Out) ──> Ineligible
              │    (Exempt if Mandatory)│     (Except if Mandatory)
              └─────────────────────────┘
                           │
                           ▼
              ┌─────────────────────────┐
              │ 5. Suppression / Bounce │ ── (Hard Bounced) ──> Ineligible
              └─────────────────────────┘
                           │
                           ▼
              ┌─────────────────────────┐
              │ 6. Quiet Hours Check    │ ── (In Quiet Window) ──> Defer / Suppress
              └─────────────────────────┘
                           │
                           ▼
              ┌─────────────────────────┐
              │ 7. Fallback Activation  │ ── (WebSocket -> IN_APP)
              └─────────────────────────┘
                           │
                           ▼
            [ Final Selected Channels ]
```

---

## 4. Recipient Preferences and Quiet Hours Policy

### 4.1 Recipient Preferences
- HirrApp maintains recipient channel preferences in `NotificationPreference`.
- If a user disables notifications globally (`enabled = false`) or explicitly opts out of a channel (e.g., `emailNotifications = false`), the channel is excluded with reason `CHANNEL_SUPPRESSED_USER_PREFERENCE`.
- **Exception**: For mandatory security events (`MANDATORY_SECURITY_OVERRIDE`), user opt-outs are bypassed for essential channels (`EMAIL` and `IN_APP`).

### 4.2 Quiet Hours Policy
- Users can define quiet hour windows (e.g., 22:00 to 07:00 in their local timezone).
- During quiet hours:
  - **`CRITICAL` events**: Immediately dispatched regardless of quiet hours.
  - **`HIGH` events**: Dispatched via silent channels (`IN_APP`) while noisy channels (`EMAIL`, `SMS`) are suppressed or deferred.
  - **`NORMAL` & `LOW` events**: Deferred until quiet hours conclude, or aggregated into a morning digest.

---

## 5. Subscription Entitlement Enforcement

As established in Modules 26–29:
- Advanced channels like outbound `WEBHOOK` and bulk `SMS` require enterprise-tier subscription entitlements (`ENT_NOTIFICATION_OUTBOUND_WEBHOOK`).
- If the tenant's cached or authoritative subscription projection does not grant the required entitlement, the channel is rejected with reason `CHANNEL_INELIGIBLE_SUBSCRIPTION_ENTITLEMENT`.
- Fallback channels (such as `IN_APP`) are evaluated so the recipient still receives the critical communication.

