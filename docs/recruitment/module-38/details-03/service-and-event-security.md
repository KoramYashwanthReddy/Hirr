# Service-to-Service & Event Security Report

## 1. Transactional Outbox Security
Events published via the Transactional Outbox (Module 29) preserve tenant and user context in the event envelope:

```json
{
  "eventId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "eventType": "APPLICATION_SUBMITTED",
  "aggregateType": "JOB_APPLICATION",
  "aggregateId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "tenantId": "11111111-1111-1111-1111-111111111111",
  "initiatedBy": "22222222-2222-2222-2222-222222222222",
  "payload": { ... }
}
```

---

## 2. Event Consumption & Idempotency
- When an asynchronous consumer processes an event, the `tenantId` is extracted from the envelope and bound to the background execution context.
- Idempotency handlers (Module 30) store processed message IDs in `processed_messages` keyed by `(message_id, consumer_group)` to prevent replay attacks and duplicate side effects.\n