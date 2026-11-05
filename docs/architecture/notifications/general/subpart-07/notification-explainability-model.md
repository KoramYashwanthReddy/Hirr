# Notification Explainability Model & Decision Auditing

## 1. Executive Summary

This document specifies the notification explainability model and decision audit architecture for the HirrApp Notification and Email Microservices architecture, implemented as part of **Module 32**. This model provides transparent, deterministic, and verifiable answers to why a notification was dispatched, suppressed, deferred, or rejected across all delivery channels.

The explainability layer directly preserves the structured decision outputs produced by the **Module 31 Decision Engine**, preventing redundant policy evaluations while guaranteeing immutable auditability and strict tenant boundary isolation.

---

## 2. Decision Capture & Persistence Architecture

The decision audit lifecycle integrates into the notification processing pipeline without altering existing delivery mechanics:

```
[ Inbound Notification Request ]
              │
              ▼
  ┌────────────────────────┐
  │ Module 31              │
  │ Decision Engine        │ ── (Evaluates Relevance, Priority, Channels)
  └────────────────────────┘
              │
              ├──────────────────────────────────────────────┐
              ▼                                              ▼
  ┌────────────────────────┐                    ┌────────────────────────┐
  │ Notification Service   │                    │ Decision Audit Store   │
  │ (Dispatches Channels & │                    │ (notification_decision │
  │  Persists Notification)│                    │  _audits)              │
  └────────────────────────┘                    └────────────────────────┘
              │                                              │
              │ Notification ID                              │
              └──────────────── (Links Decision) ────────────┘
```

### 2.1 Audit Data Model (`NotificationDecisionAudit`)

Every decision evaluation produces an immutable record in `notification_decision_audits`:

| Column | Type | Nullable | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | No | Primary key. |
| `decision_id` | `VARCHAR(80)` | No | Stable unique UUID identifying the decision. |
| `notification_id` | `BIGINT` | Yes | Linked notification ID (null if suppressed/rejected). |
| `tenant_id` | `BIGINT` | Yes | Multi-tenant organization partition. |
| `user_id` | `BIGINT` | Yes | Recipient user ID. |
| `event_type` | `VARCHAR(80)` | Yes | Canonical domain event identifier. |
| `outcome` | `VARCHAR(40)` | No | Canonical decision outcome enum. |
| `effective_priority`| `VARCHAR(20)` | No | Assigned priority tier (`CRITICAL`, `HIGH`, `NORMAL`, `LOW`). |
| `selected_channels` | `VARCHAR(255)` | Yes | Comma-separated list of qualified delivery channels. |
| `suppressed_channels`| `VARCHAR(2000)`| Yes | Map of excluded channels and specific exclusion reasons. |
| `deferred_channels` | `VARCHAR(1000)`| Yes | Map of deferred channels (quiet hours, digest). |
| `reason_codes` | `VARCHAR(1000)`| Yes | Comma-separated list of structured reason codes. |
| `primary_reason_code`| `VARCHAR(60)` | Yes | Primary reason code governing the decision. |
| `explanation` | `VARCHAR(2000)`| Yes | Machine and operator diagnostic summary. |
| `matched_policy_key`| `VARCHAR(100)` | Yes | Specific policy key applied. |
| `matched_policy_version`| `INT` | Yes | Version of policy evaluated. |
| `correlation_id` | `VARCHAR(120)` | Yes | Distributed correlation tracing identifier. |
| `idempotency_key`| `VARCHAR(255)` | Yes | Deduplication key. |
| `fallback_applied`| `BOOLEAN` | No | True if channel fallback (e.g. WebSocket $\to$ in-app) was applied. |
| `dry_run` | `BOOLEAN` | No | True if evaluated via preview mode without side effects. |
| `evaluated_at` | `TIMESTAMP` | No | Immutable evaluation timestamp. |

---

## 3. Two-Tiered Explanation Views

To balance operational debugging needs against privacy and security, the system exposes two distinct explanation views:

### 3.1 Recipient View (`NotificationExplanationResponse`)
Exposed via `GET /api/v1/notifications/{id}/explanation` to authenticated recipients:
- **Sanitized Information**: Explains *why* the user received the notification (e.g., "Delivered to in-app inbox and email based on your notification preferences.").
- **Quiet Hours Awareness**: Explicitly indicates whether quiet hours delayed or restricted delivery to silent channels.
- **Fallback Awareness**: Informs the user if fallback to in-app inbox occurred to guarantee message receipt.
- **Privacy Protection**: Omits internal tenant IDs, provider configurations, security rule names, and other recipients' metadata.

### 3.2 Administrative & Operator View (`AdminDecisionExplanationResponse`)
Exposed via `GET /api/v1/admin/notification-decisions/{decisionId}` to authorized administrators:
- **Complete Audit Trail**: Displays all reason codes, matched policies, policy versions, channel exclusion maps, and raw correlation IDs.
- **Tenant Scope Enforcement**: Company administrators can only inspect decision records belonging to their tenant; Super Admins can audit across all tenants.

---

## 4. Immutability & Correlation Guarantees

1. **Immutable Historical Records**: Once persisted, decision audits are never updated or overwritten by retries or subsequent evaluations.
2. **Post-Creation Linking**: When a decision allows dispatch and the notification is persisted, `explainabilityService.linkDecisionToNotification` associates the notification ID without altering the original evaluation parameters.
3. **Suppressed & Rejected Event Auditing**: Notifications that are suppressed or rejected still persist their decision record (with `notification_id = null`), ensuring that dropped or blocked messages remain fully auditable.

