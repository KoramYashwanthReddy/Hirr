# Notification & Email Microservices — Subscription Event-to-Notification Mapping Matrix

## 1. Overview
When a subscription lifecycle event is emitted by `hyrrapp-billing-service`, the `hyrrapp-notification-service` maps the event to a specific notification workflow, resolves the appropriate recipient within the workspace tenant, checks delivery eligibility, and schedules multi-channel delivery.

This document details the authoritative **Event-to-Notification Mapping Matrix (Module 26)**.

---

## 2. Event-to-Notification Workflow Matrix

| Inbound Event Type | Notification Type | Default Channel | Intended Recipient | Template / Render Mechanism | Required Business Data | Duplicate Prevention Strategy | Test Coverage |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`subscription.created`** | `GENERAL` | IN_APP | Workspace Admin (`userId=companyId`) | `tpl-general-notice-v1` | `subscriptionId, planCode` | Consumer inbox `(eventId, consumerName)` | `Module26SubscriptionNotificationIntegrationTest` |
| **`subscription.activated`** | `SUBSCRIPTION_ACTIVATED` | IN_APP + EMAIL | Billing Admin / Company Owner | `tpl-general-notice-v1` (Context: SUBSCRIPTION) | `subscriptionId, companyId, planCode` | Deduplicated via `notification_consumer_inbox` | `Module26SubscriptionNotificationIntegrationTest.testSubscriptionActivatedEventCreatesNotification` |
| **`subscription.plan-changed`** | `SUBSCRIPTION_UPDATED` | IN_APP + EMAIL | Billing Admin | `tpl-general-notice-v1` | `subscriptionId, planCode, transitionReason` | Monotonic `planVersion` check in inbox coordinator | `Module26SubscriptionNotificationIntegrationTest.testSubscriptionPlanChangedEventCreatesNotification` |
| **`subscription.cancellation-scheduled`** | `SUBSCRIPTION_CANCELLED` | IN_APP + EMAIL | Workspace Admin | `tpl-general-notice-v1` | `subscriptionId, cancelEffectiveAt` | Deduplicated via `notification_consumer_inbox` | `Module26SubscriptionLifecycleAndBillingTest` |
| **`subscription.cancellation-reversed`** | `SUBSCRIPTION_UPDATED` | IN_APP | Workspace Admin | `tpl-general-notice-v1` | `subscriptionId, planCode, newStatus` | Consumer inbox deduplication | `Module26SubscriptionLifecycleAndBillingTest` |
| **`subscription.resumed`** | `SUBSCRIPTION_UPDATED` | IN_APP | Workspace Admin | `tpl-general-notice-v1` | `subscriptionId, planCode` | Consumer inbox deduplication | `Module26SubscriptionLifecycleAndBillingTest` |
| **`subscription.cancelled`** | `SUBSCRIPTION_CANCELLED` | IN_APP + EMAIL | Billing Admin / Owner | `tpl-general-notice-v1` | `subscriptionId, transitionReason` | Deduplicated via `notification_consumer_inbox` | `Module26SubscriptionNotificationIntegrationTest.testSubscriptionCancelledEventCreatesNotification` |
| **`subscription.expired`** | `SUBSCRIPTION_EXPIRED` | IN_APP + EMAIL | Company Owner & Recruiters | `tpl-general-notice-v1` | `subscriptionId, planCode` | Deduplicated via `notification_consumer_inbox` | `Module26SubscriptionNotificationIntegrationTest.testSubscriptionExpiredEventCreatesNotification` |

---

## 3. Recipient Resolution Logic

Since `SubscriptionLifecycleEventPayload` represents a company-level business transition, the recipient resolution engine applies a deterministic cascade:

```mermaid
flowchart TD
    Inbound["Inbound Subscription Event"] --> CheckDirectUser{Is userId / email in payload?}
    CheckDirectUser -->|Yes| SetUser["targetUserId = payload.userId<br/>targetUserEmail = payload.email"]
    CheckDirectUser -->|No| CheckCompany{Is companyId / tenantId present?}
    CheckCompany -->|Yes| ResolveCompany["targetUserId = companyId<br/>targetUserEmail = billingEmail OR<br/>billing-admin@company{companyId}.hyrrapp.local"]
    CheckCompany -->|No| Reject["Reject Event: Recipient Cannot Be Resolved"]
    SetUser --> Complete["Dispatch Notification Command"]
    ResolveCompany --> Complete
```

1. **Direct Recipient Override**: If `userId` or `email` is present, it is prioritized.
2. **Billing Contact Override**: If `billingEmail` is present, it is assigned as `recipientEmail`.
3. **Workspace Default**: If individual user IDs are not supplied in the billing event, `targetUserId` defaults to `companyId` (representing the primary workspace billing administrator account) and email is resolved to `billing-admin@company{companyId}.hyrrapp.local`.

---

## 4. Delivery Channel & Eligibility Rules
- **Critical Administrative Classification**: Subscription activations, cancellations, and expiration alerts are categorized as high-priority account notifications.
- **Preference Evaluation**: In-app notifications are delivered to the workspace inbox unconditionally. Email dispatch respects global email settings and provider health status.
- **Simulated Test Isolation**: In test profiles (`test`), email delivery runs via simulated SMTP (`EmailNotificationService` simulated sender), preventing external email dispatch while verifying template rendering and lifecycle state transitions.

