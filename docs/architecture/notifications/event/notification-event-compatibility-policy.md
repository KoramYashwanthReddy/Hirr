# Notification Asynchronous Event Compatibility & Schema Evolution Policy

## 1. Event-Driven Architecture Overview

The HirrApp asynchronous ecosystem relies on decoupled domain services publishing events over the message bus (Redis Pub/Sub / RabbitMQ). The Notification Service acts as both an event consumer (e.g. ingesting `subscription.tier.changed`, `job.application.status_changed`) and an event producer (e.g. `notification.requested`, `notification.delivery.attempted`).

To ensure that independent microservices can be deployed and evolved on disparate release cadences without service lock-step, this policy sets strict rules for event schema evolution.

---

## 2. Event Envelope & Payload Structure

Every domain event must conform to the canonical HirrApp Event Envelope:

```json
{
  "eventId": "uuid-v4",
  "eventType": "subscription.tier.changed",
  "schemaVersion": "1.0.0",
  "occurredAt": "2026-11-01T01:00:00Z",
  "tenantId": 10,
  "producer": "hyrrapp-billing-service",
  "correlationId": "corr-uuid",
  "payload": {
    "userId": 701,
    "companyId": 1001,
    "previousTier": "FREE",
    "currentTier": "ENTERPRISE",
    "effectiveAt": "2026-11-01T01:00:00Z"
  },
  "metadata": {
    "traceId": "trace-uuid",
    "featureFlags": []
  }
}
```

---

## 3. Forward and Backward Schema Compatibility Rules

### Rule 1: Additive-Only Evolution within Major Versions
- Any new event field MUST be optional.
- The `required` array in JSON schemas (Draft 2020-12) can never have new required attributes added in minor schema revisions (`v1.1`, `v1.2`).
- Producers can introduce new fields at any time; consumers must safely ignore unknown fields.

### Rule 2: Open Content Models (`additionalProperties: true` or open `metadata`)
- Event payloads must not strictly forbid additional properties unless explicitly version-pinned.
- Command objects and event models in Spring Boot use `@JsonIgnoreProperties(ignoreUnknown = true)` and `spring.jackson.deserialization.FAIL_ON_UNKNOWN_PROPERTIES: false`.

### Rule 3: Enum Evolution with Fallback Handling
- Event types and enum constants (such as `NotificationChannel`, `NotificationType`, `SubscriptionPlan`) expand over time.
- Consumers must not fail catastrophically when encountering an unmapped enum value; they must default to a safe fallback (e.g., `NotificationType.GENERAL` or `NotificationChannel.IN_APP`) or route to a dead-letter queue (DLQ) with an explanatory reason.

### Rule 4: Prohibited Event Mutations
- Renaming fields (e.g., `userId` -> `recipientId`) without supporting both during a transition period is forbidden.
- Changing types (e.g., numeric ID to string GUID) requires publishing under a new `eventType` or bumping `schemaVersion` to `2.0.0`.
- Deleting fields requires an RFC 8594-aligned deprecation notice and a minimum 6-month notice period before removal from schemas.

---

## 4. Idempotency & Replay Compatibility

Because asynchronous message brokers provide at-least-once delivery guarantees, schema evolution must preserve event idempotency:
- Every event maintains an immutable `eventId` or `idempotencyKey`.
- Deduplication records in the notification inbox use `idempotencyKey` + `tenantId` composite constraints.
- Retrying older serialized versions of an event must yield identical state transitions as when first processed.

