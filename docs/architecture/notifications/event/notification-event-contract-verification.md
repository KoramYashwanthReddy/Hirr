# Notification Event Contract Verification (Module 39)

## 1. Domain Event Architecture
The HirrApp Notification Service interacts with the enterprise messaging fabric to process upstream domain events and coordinate downstream notification delivery actions.

## 2. Inbound Event Contracts
The service consumes event envelopes adhering to the standard schema:
```json
{
  "eventId": "evt-77f6b9c2-5c1a-4d40-8b1b-029471168192",
  "eventType": "SUBSCRIPTION_TIER_CHANGED",
  "aggregateType": "COMPANY_SUBSCRIPTION",
  "aggregateId": "1002",
  "timestamp": "2026-11-01T00:45:00Z",
  "version": 2,
  "tenantId": 1002,
  "payload": {
    "companyId": 1002,
    "planTier": "PROFESSIONAL",
    "subscriptionStatus": "ACTIVE",
    "effectiveFrom": "2026-11-01T00:00:00Z",
    "entitledFeatures": [
      "SMS_CHANNEL",
      "CUSTOM_TEMPLATES",
      "HIGH_THROUGHPUT_BATCH"
    ]
  }
}
```

### Verified Inbound Event Types
1. **Subscription Events (Module 29)**:
   - `SUBSCRIPTION_CREATED`: Creates new local projection record with default tier entitlements.
   - `SUBSCRIPTION_TIER_CHANGED`: Updates entitled feature set and applies optimistic version check.
   - `SUBSCRIPTION_CANCELLED`: Marks projection inactive, disabling premium delivery channels while maintaining essential compliance channels.
   - `SUBSCRIPTION_RECONCILIATION_REQUESTED`: Triggers targeted out-of-sync reconciliation against the billing service.
2. **Recruitment & Workflow Events (Module 33)**:
   - `APPLICATION_STATUS_CHANGED`: Triggers automation rules evaluating conditions like `status EQUALS HIRED`.
   - `INTERVIEW_SCHEDULED`: Triggers candidate reminder workflow.
   - `OFFER_GENERATED`: Triggers multi-channel expedited delivery with essential priority.

## 3. Outbox Pattern & Event Deduplication
1. **Inbox Deduplication**:
   - `eventId` deduplication table stores processed message IDs with TTLs.
   - Duplicate events are detected and acknowledged without reprocessing or state corruption.
2. **Transactional Outbox Table (`notification_outbox`)**:
   - Stores serialized event payloads within the same local database transaction as the business entity update.
   - Dedicated outbox publisher polls pending records with distributed locking, dispatches to broker, and transitions record status to `SENT`.
3. **Idempotency Key Enforcement**:
   - Unique index on `idempotency_key` ensures that re-delivered messages do not create duplicate notification records.

