# Module 37: Event-Driven Outbox, Inbox & Notifications Integration Report

## 1. Asynchronous Architecture & Event Flow

To prevent dual-write anomalies and guarantee at-least-once message delivery across recruitment microservices, HirrApp couples the **Transactional Outbox Pattern** (Module 29) with the **Consumer Inbox Pattern** (Module 30).

```
[ Business Mutation Transaction ]
         ├── 1. Persist Domain Entity (e.g., JobOffer: ACCEPTED)
         └── 2. Insert Outbox Record (`outbox_events`) in SAME DB Transaction
         │
         ▼ (Transaction Commits Atomically)
[ Outbox Event Poller / Publisher ] ──> `OutboxPublisher`
         │
         ▼ (Publishes to Kafka / RabbitMQ / Local Broker)
[ Consumer Layer ]
         │
         ▼
[ Consumer Inbox Deduplication Gate ]
         │
         ├── Check `consumer_inbox` (`eventId` + `consumerName`)
         ├── If Already Processed: Ack & Skip (Idempotent No-Op)
         └── If New: Acquire Lease & Execute Handler
                     │
                     ├── `RecruitmentNotificationConsumer`: Send emails & in-app alerts
                     ├── `RecruitmentAnalyticsProjectionConsumer`: Increment daily read models
                     └── `RecruitmentCacheInvalidationConsumer`: Evict stale cache keys
```

---

## 2. Idempotency Verification Evidence

As verified in `RecruitmentCrossServiceIntegrationTest`:
1. When an identical event `RECRUITMENT_OFFER_ACCEPTED` arrives a second time with the same `eventId`, `consumerInboxService.claimExecution()` returns `canExecute = false` and status `ALREADY_PROCESSED`.
2. No duplicate notification emails are dispatched.
3. No duplicate analytics metrics are aggregated.

