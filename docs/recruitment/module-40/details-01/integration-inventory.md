# Integration Architecture Inventory

## 1. Overview

This document provides a complete inventory of all integration components, producers, consumers, contracts, transaction boundaries, retry policies, and recovery mechanisms governing HirrApp recruitment workflows.

---

## 2. Integration Pathways Catalog

| Integration ID | Producer | Consumer | Trigger | Contract / Schema | Delivery Model | Transaction Boundary | Retry Policy | Idempotency Protection | Failure Handling | Recovery Mechanism |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **INT-OUTBOX-01** | `JobApplicationService`, `JobLifecycleService`, `JobOfferLifecycleService` | `TransactionalOutboxService` | Domain state transition / REST request | CloudEvents `EventEnvelope<T>` | At-least-once | Atomic with business entity update (`Propagation.REQUIRED`) | None (synchronous insert) | Stable UUID `eventId` | Business transaction rollback | None needed (rolled back together) |
| **INT-RELAY-02** | `ReliableOutboxEventPublisher` | Kafka Transport / Internal Event Bus | Scheduled sweep (`@Scheduled(fixedDelay=5000)`) | `OutboxKafkaMessage`, `DomainEvent` | At-least-once | Transport executed OUTSIDE database transaction | Exponential backoff (2s $\to$ 300s) + jitter | Leased claim tokens (30s) | Rescheduled to `PENDING` with backoff; `DEAD_LETTER` after 5 attempts | `recoverExpiredClaims()`, operator replay (`replayPoisonedEvent`) |
| **INT-INBOX-03** | `DefaultConsumerInboxService` | Recruitment Consumers (`ApplicationProjection`, `Onboarding`, `Audit`) | Incoming Kafka record / internal bus event | `ConsumerRecordMetadata` + Payload | Effectively-once | Atomic with local projection update | Bounded exponential retry (3 attempts) | Database unique constraint on `(event_id, consumer_name)` | `RETRY_PENDING` on transient error; `QUARANTINED` on poison pill | Scheduled inbox retry, operator replay via `/api/v1/recruiter/consumer-inbox` |
| **INT-SAGA-04** | `DefaultSagaCoordinator` | Saga Participants (`RecruitmentOnboardingSagaDefinition`) | Offer acceptance event | `RecruitmentOnboardingContext` | Orchestrated Saga | ACID per step; reverse compensation on forward step failure | Configurable step retry (max 3) | Idempotency key `(sagaId:stepName)` | Status `COMPENSATING` $\to$ `COMPENSATED` or `FAILED_COMPENSATION` | Automated compensation, `/api/v1/recruiter/consistency/reconcile/sweep` |
| **INT-NOTIF-05** | `RecruitmentNotificationConsumer` | `RecruitmentNotificationServiceImpl`, Email Provider | Domain event / Background Job | `NotificationDispatchedPayload` | At-least-once | Decoupled from core recruitment transactions | 3 retries with backoff | Delivery key deduplication (`deliveryRef`) | Delivery marked `FAILED`, recorded in `NotificationDeliveryAttempt` | Scheduled background retry worker (`RecruitmentRetryJobHandler`) |
| **INT-ANALYTICS-06**| `RecruitmentAnalyticsConsumer` | Analytics Read Models (`recruitment_analytics_daily`) | Domain event | `ApplicationStageChangedPayload`, etc. | At-least-once | Read-model transaction decoupled from authoritative entities | 3 retries | Consumer inbox deduplication | Marked `RETRY_PENDING` without rolling back authoritative state | Periodic projection sweep / rebuild |
| **INT-CACHE-07** | Cache Invalidation Listeners | Redis / In-Memory Cache Store | Entity update event | Cache evict key (`recruitment:job:{id}`) | Best-effort | After transaction commit (`@TransactionalEventListener`) | None | Deterministic key eviction | Logged warning; queries fall back to database | Automatic TTL expiration, DB query cache reload |
| **INT-HTTP-08** | External Calendar / Webhook Clients | Google Calendar, Outlook, Webhooks | Interview scheduling, Candidate webhook | JSON Webhook Payload / REST API | At-least-once | Asynchronous via Webhook Engine / Calendar Service | Exponential backoff | Unique event/delivery ID | Marked `FAILED`, webhook DLQ | Operator redelivery, calendar sync reconciliation sweep |

