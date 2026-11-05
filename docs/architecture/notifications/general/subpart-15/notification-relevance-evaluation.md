# Notification Relevance Evaluation Architecture

## 1. Executive Summary

This document specifies the notification relevance evaluation engine for the HirrApp Notification and Email Microservices architecture, implemented as part of **Module 31**. The relevance evaluation layer acts as the initial gatekeeper in the notification decision pipeline, guaranteeing that every candidate notification is evaluated against deterministic relevance policies, recipient eligibility rules, security overrides, freshness/staleness thresholds, and idempotency constraints before resources are consumed in dispatch or channel routing.

---

## 2. Decision Pipeline & Stage Sequencing

The notification evaluation process follows a strict 3-stage deterministic pipeline:

```
[ Inbound Notification Request ]
              │
              ▼
   ┌────────────────────────────────────────┐
   │  Stage 1: Relevance Evaluation         │  <── Evaluates event contracts, expiry,
   │  (NotificationRelevanceEvaluator)       │      tenant context, & idempotency
   └────────────────────────────────────────┘
              │ (ELIGIBLE_IMMEDIATE / DEFERRED)
              ▼
   ┌────────────────────────────────────────┐
   │  Stage 2: Priority Assignment          │  <── Assigns CRITICAL / HIGH / NORMAL / LOW
   │  (NotificationPriorityAssigner)        │      Defends against untrusted priority inflation
   └────────────────────────────────────────┘
              │
              ▼
   ┌────────────────────────────────────────┐
   │  Stage 3: Channel Selection & Fallback │  <── Resolves candidate channels, entitlements,
   │  (NotificationChannelSelector)         │      recipient preferences, quiet hours & fallbacks
   └────────────────────────────────────────┘
              │
              ▼
    [ Final Decision Result ]
```

---

## 3. Relevance Criteria and Rules

### 3.1 Event Classification & Mandatory vs Optional Notifications

Notifications in HirrApp are categorized into two fundamental governance categories:

| Category | Event Types | Mandatory Policy Override | User Preference Bypass |
| :--- | :--- | :--- | :--- |
| **Mandatory Security & Operational** | `AUTH_PASSWORD_RESET_REQUESTED`, `AUTH_SECURITY_ACCOUNT_CHANGED`, `BILLING_INVOICE_PAYMENT_FAILED`, `LEGAL_TERMS_UPDATED` | **YES** (`MANDATORY_SECURITY_OVERRIDE`) | Recipient notification disabled flags are bypassed on essential channels (`EMAIL`, `IN_APP`). |
| **Optional Engagement & Business** | `APPLICATION_STATUS_CHANGED`, `INTERVIEW_SCHEDULED`, `COMMUNICATION_DIGEST`, `NEW_MATCHING_JOBS` | **NO** | Strictly honors user opt-outs, category preferences, and quiet hours. |

### 3.2 Tenant Boundary Isolation & Cross-Tenant Defense

To ensure strict multi-tenant integrity across HirrApp:
1. Every evaluation request requires an explicit `tenantId`.
2. If `tenantId` is missing, malformed, or blank, the decision immediately yields `NotificationDecisionOutcome.REJECTED` with reason code `TENANT_ISOLATION_VIOLATION`.
3. If the recipient entity belongs to a distinct company/tenant than the evaluation context, the request is rejected with `RECIPIENT_INELIGIBLE_INACTIVE`.

### 3.3 Duplicate Delivery & Idempotency Key Evaluation

To prevent spam, race conditions, or duplicate dispatches from at-least-once message brokers (Kafka/RabbitMQ):
1. The evaluator inspects `NotificationDecisionRequest.idempotencyKey()`.
2. When provided, the evaluator queries the repository (`notificationRepository.findByIdempotencyKeyAndTenantId`).
3. If an existing record exists with identical key and tenant context, the outcome resolves to `NotificationDecisionOutcome.SUPPRESSED` with reason code `SUPPRESSED_DUPLICATE_DELIVERY`.

### 3.4 Expiration and Staleness Verification

Real-time and business alerts have definitive validity windows:
1. If `expiresAt` is populated and `expiresAt.isBefore(Instant.now())`, the notification is deemed stale.
2. The outcome resolves to `NotificationDecisionOutcome.SUPPRESSED` with reason code `SUPPRESSED_EXPIRED_OR_STALE`.
3. Dispatch is blocked, preventing outdated or misleading notifications from reaching candidate inboxes.

---

## 4. Evaluator Output & Reason Code Schema

The `NotificationRelevanceEvaluator` emits an intermediate relevance assessment consumed by the orchestrator:

```java
public record RelevanceEvaluation(
    boolean relevant,
    NotificationDecisionOutcome outcome,
    NotificationDecisionReasonCode primaryReasonCode,
    boolean mandatoryOverride,
    String rationale
) {}
```

### Supported Reason Codes for Relevance:
- `RELEVANT_IMMEDIATE_ACTION_REQUIRED`: High-urgency actionable event (e.g., password reset, interview schedule).
- `RELEVANT_INFORMATIONAL_ALERT`: Standard informational update (e.g., job application status change).
- `MANDATORY_SECURITY_OVERRIDE`: Security alert exempt from recipient opt-outs.
- `SUPPRESSED_DUPLICATE_DELIVERY`: Duplicate event delivery suppressed via idempotency key.
- `SUPPRESSED_EXPIRED_OR_STALE`: Stale notification past its expiration threshold.
- `RECIPIENT_INELIGIBLE_INACTIVE`: Recipient marked inactive, deleted, or cross-tenant.
- `TENANT_ISOLATION_VIOLATION`: Missing or mismatched tenant execution context.

