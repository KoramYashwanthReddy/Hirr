# Module 34 — Outbox & Notification Integration

## 1. Outbox Event Publishing Integration
Recruitment operations do not trigger notifications synchronously inside business database transactions. Instead, they leverage Module 29 Transactional Outbox and Module 30 Event Processing:

1. **Transactional Outbox Commit:** When an offer is released (`OfferDeliveryAndNegotiationService.deliverOffer`), a `JOB_OFFER_DELIVERED` domain event is written to the `recruitment_outbox_events` table within the same ACID database transaction.
2. **Asynchronous Polling & Dispatch:** The outbox publisher polls the event and dispatches it to `RecruitmentEventDispatcher`.
3. **Consumer Deduplication:** `RecruitmentNotificationConsumer` implements `RecruitmentEventConsumer`. The event ID is checked against `consumer_inbox_entries` to guarantee exactly-once processing across competing consumer threads.
4. **Decoupled Notification Dispatch:** Once acknowledged by the inbox coordinator, `RecruitmentNotificationConsumer.processEvent()` is invoked to trigger multi-channel delivery.

## 2. Invariants Preserved
- **Zero Lock Contention:** External SMTP or WebSocket latencies never hold PostgreSQL locks on business tables (`job_offers`, `applications`, `interviews`).
- **No Lost Notifications:** If the application node crashes after an offer is accepted, the unpolled outbox event remains in PostgreSQL and is processed immediately upon restart.

