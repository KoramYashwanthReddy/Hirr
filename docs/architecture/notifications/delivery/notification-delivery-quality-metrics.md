# Notification Delivery Quality Metrics Architecture

## 1. Executive Summary

This document specifies the delivery quality metrics, rate definitions, and aggregation rules implemented in **Module 32** for the HirrApp Notification and Email Microservices architecture. These metrics provide unambiguous, trustworthy operational indicators for notification processing without conflating provider dispatch attempts with true receipt or engagement.

---

## 2. Notification Delivery Lifecycle Stages

To prevent inflated or ambiguous metrics, the system models five distinct evaluation and delivery stages:

```
[ Inbound Event ]
       │
       ▼
 ┌───────────────┐
 │ 1. Eligible   │  Notification qualifies under policy, relevance, and entitlements.
 └───────────────┘
       │
       ▼
 ┌───────────────┐
 │ 2. Queued     │  Accepted by internal dispatch mechanism or scheduled task.
 └───────────────┘
       │
       ▼
 ┌───────────────┐
 │ 3. Attempted  │  Delivery transport attempt initiated (e.g. SMTP connection, WebSocket push).
 └───────────────┘
       │
       ▼
 ┌───────────────┐
 │ 4. Accepted   │  External provider confirmed message receipt (e.g., SMTP 250 OK, SendGrid 202).
 └───────────────┘
       │
       ▼
 ┌───────────────┐
 │ 5. Delivered  │  Confirmed destination inbox delivery (via webhook or durable in-app record).
 └───────────────┘
       │
       ▼
 ┌───────────────┐
 │ 6. Engaged    │  Recipient read notification in app inbox (readAt != null) or submitted feedback.
 └───────────────┘
```

> [!IMPORTANT]
> **Provider Acceptance is NOT Confirmed Delivery**: External provider HTTP 200/202 responses or SMTP handoffs confirm only that the downstream MTA accepted the payload. They do not confirm delivery to the user's inbox, nor do they imply the message was opened or read.

---

## 3. Formal Metric Definitions

| Metric Name | Numerator | Denominator | Window | Unit / Range | Data Source |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`providerAcceptanceRate`** | Count of delivery records with status `SENT` or `DELIVERED` | Total dispatch attempt records | 1h, 24h, 7d, 30d | $0.0 \dots 1.0$ | `notification_delivery_records` |
| **`confirmedDeliveryRate`** | Count of delivery records with status `DELIVERED` | Total dispatch attempt records | 1h, 24h, 7d, 30d | $0.0 \dots 1.0$ | `notification_delivery_records` |
| **`terminalFailureRate`** | Count of delivery records with status `FAILED` | Total dispatch attempt records | 1h, 24h, 7d, 30d | $0.0 \dots 1.0$ | `notification_delivery_records` |
| **`suppressionRate`** | Decisions with outcome `SUPPRESSED` | Total decision audits | 1h, 24h, 7d, 30d | $0.0 \dots 1.0$ | `notification_decision_audits` |
| **`deferralRate`** | Decisions with outcome `ELIGIBLE_DEFERRED` | Total decision audits | 1h, 24h, 7d, 30d | $0.0 \dots 1.0$ | `notification_decision_audits` |
| **`readEngagementRate`** | Count of notifications with status `READ` | Total in-app notifications created | 1h, 24h, 7d, 30d | $0.0 \dots 1.0$ | `notifications` |
| **`feedbackHelpfulRate`** | Feedback count of type `HELPFUL` | Total feedback submissions | 1h, 24h, 7d, 30d | $0.0 \dots 1.0$ | `notification_feedbacks` |
| **`duplicatePreventedCount`**| Total decisions with `IRRELEVANT_ALREADY_DELIVERED` | N/A (Counter) | 1h, 24h, 7d, 30d | Integer $\ge 0$ | `notification_decision_audits` |

---

## 4. Aggregation Rules & Anti-Inflation Guarantees

1. **Retry Deduplication**: Multiple delivery attempts for a single notification are tracked under `attempt_count` on the `NotificationDeliveryRecord`, preventing retried messages from artificially inflating distinct logical message counts.
2. **Channel Independence**: Multi-channel notifications produce separate delivery records per channel (e.g. `IN_APP` and `EMAIL`), allowing channel-specific failure rates to be evaluated independently without treating partial delivery as a total failure.
3. **Denominator Precision**: If the denominator of any rate metric is zero (e.g. 0 dispatch attempts during an idle maintenance window), the system returns clean baseline defaults (`1.0` for acceptance/delivery, `0.0` for failure/suppression) rather than failing with division-by-zero errors.
4. **Tenant Isolation in Aggregations**: All queries executed by company administrators are constrained by `WHERE tenant_id = :tenantId`.

