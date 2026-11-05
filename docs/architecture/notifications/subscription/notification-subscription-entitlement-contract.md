# Notification Subscription Entitlement Contract

## 1. Overview & Separation of Concerns

Under enterprise microservice design, **data ownership and business authority must remain strictly segregated**:
- **Billing Service (Owner of Monetization):** Authoritative source for subscription tiers, usage counters, quota allocations, plan capabilities, payment processing, and pricing.
- **Notification Service (Consumer of Entitlements):** Authoritative source for notification dispatch, email templating, inbox storage, delivery tracking, and channel eligibility.

**Architectural Boundary:**
Module 27 establishes the **entitlement contract metadata** on notification features without implementing billing logic or evaluating subscription quotas inside the notification microservice. Local quota enforcement and billing calls are strictly deferred to **Module 28 (Entitlement Enforcement & Usage Quotas)** and **Module 29 (Subscription Reconciliation)**.

```
+------------------------------------+          +------------------------------------+
|    Notification Microservice       |          |       Billing Microservice         |
|  (HyrrApp Notification Service)    |          |     (HyrrApp Billing Service)      |
+------------------------------------+          +------------------------------------+
|  Notification Feature Catalog:     |          |  Subscription Plan Capabilities:   |
|    - ENTERPRISE_WEBHOOK            |          |    - ENT_NOTIFICATION_OUTBOUND_... |
|      requires:                     | Contract |    - Quota: 50,000 dispatches/mo   |
|      "ENT_NOTIFICATION_OUTBOUND..."| =======> |    - Hard / Soft Cap Rules         |
|                                    | Metadata |                                    |
|  Channel Eligibility Evaluator:    |          |  RecruitmentEntitlementService     |
|    - Flags requiredEntitlementId   |          |    - Evaluates active company plan |
|    - Does NOT deduct quota here    |          |    - Records metered usage         |
+------------------------------------+          +------------------------------------+
```

---

## 2. Entitlement Identifier Specification

The notification service declares 4 canonical entitlement identifiers for premium features:

| Entitlement Identifier | Associated Feature | Target Capability | Monetization Model | Default Tier Inclusion |
|---|---|---|---|---|
| `ENT_NOTIFICATION_SMS_REMINDERS` | `INTERVIEW_REMINDER` | Cellular SMS countdown alerts | Metered per-message quota | Enterprise Tier |
| `ENT_NOTIFICATION_BILLING_ALERTS` | `SUBSCRIPTION_LIFECYCLE` | Multi-seat billing & payment notices | Company subscription plan feature | Standard & Enterprise |
| `ENT_NOTIFICATION_CUSTOM_DIGEST` | `COMMUNICATION_DIGEST` | Configurable weekly/daily recruiter digests | Feature toggle entitlement | Professional & Enterprise |
| `ENT_NOTIFICATION_OUTBOUND_WEBHOOK`| `ENTERPRISE_WEBHOOK` | Real-time webhook push to customer ATS/HRIS | High-volume metered payload quota | Enterprise Tier |

---

## 3. Eligibility Response Contract

When `ChannelEligibilityEvaluator.evaluate(context)` runs, it includes the `requiredEntitlementId` in the result:

```json
{
  "eligible": true,
  "deferred": false,
  "bypassApplied": false,
  "channel": "WEBHOOK",
  "featureId": "ENTERPRISE_WEBHOOK",
  "reasonCode": "ELIGIBLE",
  "message": "Channel is eligible for delivery",
  "requiredEntitlementId": "ENT_NOTIFICATION_OUTBOUND_WEBHOOK",
  "evaluatedAt": "2026-10-31T22:08:30.097Z"
}
```

This contract allows:
1. Dispatch workers to pass the `requiredEntitlementId` to the billing service in Module 28 for quota metering.
2. Administrative consoles to show which plan tier unlocks each notification capability.
3. Zero coupling of notification database tables with billing tables (`subscription_plans`, `company_subscriptions`, `usage_metrics`).

