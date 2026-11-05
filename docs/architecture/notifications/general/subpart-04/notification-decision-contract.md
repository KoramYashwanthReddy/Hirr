# Notification Decision Contract & Explainability Architecture

## 1. Executive Summary

This document specifies the formal API and data exchange contract for the Notification Decision Engine implemented in **Module 31**, establishing the foundation for decision explainability, auditing, and observability planned for **Module 32**.

---

## 2. Decision Request Contract (`NotificationDecisionRequest`)

```json
{
  "tenantId": "tenant-corp-101",
  "recipientId": 1001,
  "recipientEmail": "candidate@example.com",
  "recipientPhone": "+15551234567",
  "eventType": "INTERVIEW_SCHEDULED",
  "requestedChannel": "WEBSOCKET",
  "requestedPriority": "HIGH",
  "title": "Interview Confirmation",
  "content": "Your interview is confirmed for tomorrow at 10:00 AM.",
  "metadata": {
    "interviewId": "int-9988",
    "jobId": "job-123"
  },
  "idempotencyKey": "evt-int-9988-v1",
  "expiresAt": "2026-11-05T10:00:00Z"
}
```

### Field Definitions:
- `tenantId` (String, Required): Multi-tenant partition identifier.
- `recipientId` (Long, Optional/Required for In-App): Unique user ID of recipient.
- `recipientEmail` (String, Optional): Verified email destination.
- `recipientPhone` (String, Optional): E.164 phone destination.
- `eventType` (String, Required): Canonical domain event identifier.
- `requestedChannel` (NotificationChannel, Optional): Explicitly requested transport.
- `requestedPriority` (NotificationPriority, Optional): Client requested urgency tier.
- `title` & `content` (String, Optional): Content payloads.
- `metadata` (Map<String, Object>, Optional): Contextual key-values.
- `idempotencyKey` (String, Optional): Deduplication key.
- `expiresAt` (Instant, Optional): Time-to-live threshold.

---

## 3. Decision Result Contract (`NotificationDecisionResult`)

```json
{
  "outcome": "ELIGIBLE_IMMEDIATE",
  "assignedPriority": "HIGH",
  "selectedChannels": ["WEBSOCKET", "IN_APP"],
  "suppressedChannels": [],
  "primaryReasonCode": "RELEVANT_IMMEDIATE_ACTION_REQUIRED",
  "decidedAt": "2026-10-31T22:50:00Z",
  "channelDecisions": {
    "WEBSOCKET": {
      "channel": "WEBSOCKET",
      "selected": true,
      "reasonCode": "CHANNEL_SELECTED_PRIMARY",
      "rationale": "Channel meets all eligibility criteria and user preference"
    },
    "IN_APP": {
      "channel": "IN_APP",
      "selected": true,
      "reasonCode": "FALLBACK_CHANNEL_ACTIVATED",
      "rationale": "Activated fallback channel to guarantee durable inbox delivery"
    }
  },
  "auditLog": [
    "Relevance evaluation passed: Relevant immediate action required",
    "Priority assigned: HIGH (Baseline mapping for event INTERVIEW_SCHEDULED)",
    "Channel WEBSOCKET selected as requested channel",
    "Channel IN_APP added as reliable fallback"
  ]
}
```

---

## 4. Canonical Reason Codes (`NotificationDecisionReasonCode`)

| Category | Reason Code | Description |
| :--- | :--- | :--- |
| **Relevance** | `RELEVANT_IMMEDIATE_ACTION_REQUIRED` | High-urgency actionable event requiring immediate dispatch. |
| | `RELEVANT_INFORMATIONAL_ALERT` | Standard informational event. |
| | `MANDATORY_SECURITY_OVERRIDE` | Critical security alert exempt from recipient opt-outs. |
| | `SUPPRESSED_DUPLICATE_DELIVERY` | Idempotency key already processed in current tenant context. |
| | `SUPPRESSED_EXPIRED_OR_STALE` | Notification timestamp exceeds `expiresAt` threshold. |
| | `RECIPIENT_INELIGIBLE_INACTIVE` | Recipient account disabled, deleted, or missing. |
| | `TENANT_ISOLATION_VIOLATION` | Context tenant does not match resource tenant. |
| **Priority** | `PRIORITY_ASSIGNED_CRITICAL_SECURITY` | Assigned CRITICAL priority for security and auth flows. |
| | `PRIORITY_ASSIGNED_HIGH_URGENCY` | Assigned HIGH priority for actionable recruitment alerts. |
| | `PRIORITY_ASSIGNED_NORMAL_OPERATIONAL`| Assigned NORMAL priority for standard operational alerts. |
| | `PRIORITY_ASSIGNED_LOW_BATCH` | Assigned LOW priority for marketing or digest alerts. |
| | `PRIORITY_CLAMPED_UNTRUSTED_INFLATION`| Untrusted caller attempted unauthorized priority escalation. |
| **Channel** | `CHANNEL_SELECTED_PRIMARY` | Channel meets all delivery criteria and recipient preference. |
| | `CHANNEL_SELECTED_REQUESTED` | Explicit client-requested channel satisfied all prerequisites. |
| | `CHANNEL_SUPPRESSED_USER_PREFERENCE` | Recipient explicitly opted out of this channel in settings. |
| | `CHANNEL_SUPPRESSED_QUIET_HOURS` | Notification suppressed or deferred due to quiet hours window. |
| | `CHANNEL_INELIGIBLE_MISSING_DESTINATION`| Recipient missing required destination (e.g. email, phone). |
| | `CHANNEL_INELIGIBLE_SUBSCRIPTION_ENTITLEMENT`| Tenant tier lacks entitlement (e.g. outbound webhooks). |
| | `CHANNEL_INELIGIBLE_TRANSPORT_OFFLINE`| Target channel transport is temporarily degraded or offline. |
| | `SUPPRESSED_BOUNCE_OR_COMPLAINT` | Email destination in bounce/complaint suppression list. |
| | `FALLBACK_CHANNEL_ACTIVATED` | Approved fallback channel activated (e.g., WebSocket $\to$ In-App). |

---

## 5. REST Diagnostic & Preview Endpoints

The decision engine exposes administrative and developer preview endpoints:

- `POST /api/v1/notification-decisions/evaluate`: Evaluates an inbound request, records decision audit trail, and returns complete decision metadata.
- `POST /api/v1/notification-decisions/preview`: "Dry run" evaluation endpoint that inspects rules, preferences, and entitlements without mutating queues, updating quotas, or triggering dispatch.

Both endpoints enforce:
1. Valid JWT authentication.
2. Tenant matching validation (`X-Tenant-Id` header vs request body).
3. Zero side effects on database state during preview.

