# Notification Priority Policy Architecture

## 1. Executive Summary

This document specifies the delivery prioritization policy and algorithm for the HirrApp Notification and Email Microservices architecture, implemented as part of **Module 31**. The priority assigner determines dispatch urgency, scheduling precedence, and fairness guarantees while rigorously preventing untrusted client priority inflation.

---

## 2. Priority Levels and Semantic Guarantees

HirrApp defines four canonical priority tiers (`NotificationPriority`):

| Priority Tier | Target Latency | Dispatch SLA | Target Channels | Typical Scenarios |
| :--- | :--- | :--- | :--- | :--- |
| **`CRITICAL`** | $< 1,000 \text{ ms}$ | Immediate synchronous queue priority | `EMAIL`, `IN_APP`, `WEBSOCKET` | Password reset, MFA codes, account compromise alerts, urgent billing failures |
| **`HIGH`** | $< 5,000 \text{ ms}$ | Immediate priority processing | `IN_APP`, `EMAIL`, `WEBSOCKET` | Interview invitations, candidate offers, live recruiter messaging |
| **`NORMAL`** | $< 30,000 \text{ ms}$ | Standard asynchronous processing | `IN_APP`, `EMAIL`, `WEBHOOK` | Application status changes, pipeline stage progressions, profile views |
| **`LOW`** | Best effort / Batch | Deferred or digested | `IN_APP`, `EMAIL` | Weekly candidate recommendations, aggregated system digests |

---

## 3. Deterministic Priority Assignment Model

The priority assignment engine evaluates three dimensions:
1. **Event Type & Category**: Fixed baseline priority mapped from system domain catalogs.
2. **Mandatory Security Flag**: If relevance evaluation marked the notification as `MANDATORY_SECURITY_OVERRIDE`, the event is automatically assigned `CRITICAL` or `HIGH`.
3. **Requested Client Priority & Inflation Defense**: Untrusted external callers or API Gateway requests cannot arbitrarily escalate notifications to `CRITICAL`.

### 3.1 Mapping Rules

| Event Type Pattern | Baseline Priority | Rationale Code |
| :--- | :--- | :--- |
| `AUTH_PASSWORD_RESET*`, `*SECURITY*`, `*MFA*` | `CRITICAL` | `PRIORITY_ASSIGNED_CRITICAL_SECURITY` |
| `INTERVIEW_SCHEDULED`, `*OFFER*`, `*URGENT*` | `HIGH` | `PRIORITY_ASSIGNED_HIGH_URGENCY` |
| `APPLICATION_*`, `RECRUITMENT_*`, `CALENDAR_*` | `NORMAL` | `PRIORITY_ASSIGNED_NORMAL_OPERATIONAL` |
| `*DIGEST*`, `*RECOMMENDATION*`, `*MARKETING*` | `LOW` | `PRIORITY_ASSIGNED_LOW_BATCH` |

---

## 4. Priority Inflation Defense (Anti-Tampering)

When API clients or web frontend applications submit a `requestedPriority`:
1. If the event category is **informational or batch** (e.g., `APPLICATION_STATUS_CHANGED` or `COMMUNICATION_DIGEST`), a client requesting `CRITICAL` is clamped to the system maximum permissible for that event type (e.g., `HIGH` or `NORMAL`).
2. A reason code `PRIORITY_CLAMPED_UNTRUSTED_INFLATION` is recorded in the decision result alongside the justification.
3. This prevents malicious actors or misconfigured integration clients from starving critical security and authentication queues by flooding them with inflated alerts.

```java
// Anti-Inflation Guard Logic
if (requested != null && requested.ordinal() > baseline.ordinal()) {
    if (isSecurityOrUrgentEvent(eventType)) {
        assigned = requested; // Permitted for trusted security events
    } else {
        assigned = baseline; // Clamped to baseline policy
        reasonCode = NotificationDecisionReasonCode.PRIORITY_CLAMPED_UNTRUSTED_INFLATION;
    }
}
```

---

## 5. Fairness and Throttling Integration

Priority assignment directly governs down-stream queuing and rate limiting (Modules 10 and 28):
- `CRITICAL` notifications bypass non-critical quiet hours and rate limiter delays (though tenant quota usage remains tracked).
- `NORMAL` and `LOW` notifications are subject to standard sliding-window rate limiters, token buckets, and quiet hour deferrals.

