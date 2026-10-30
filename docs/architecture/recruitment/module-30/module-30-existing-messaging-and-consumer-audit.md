# Module 30 — Existing Messaging Infrastructure & Consumer Audit

## 1. Executive Summary

HirrApp's architecture operates as an enterprise modular monolith with high-throughput outbox publishing and reliable consumer-side inbox processing. Prior to Module 30, transactional outbox publishing was comprehensively realized in Module 29 via `TransactionalOutboxService`, `ReliableOutboxEventPublisher`, `OutboxTopicResolver`, and the `outbox_events` table. Baseline consumer-side inbox deduplication existed in `com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService` and `com.hyrrapp.common.inbox.DefaultConsumerInboxService` backed by `outbox_consumer_inbox`.

Module 30 extends this foundation into an enterprise-grade recruitment inter-service messaging, consumer idempotency, and event processing engine specifically tailored to the complex, distributed lifecycle of recruitment workflows (Modules 14 through 28).

---

## 2. Inventory of Existing Messaging & Consumer Components

| Component / File | Package | Original Purpose | Module 30 Strategy |
| :--- | :--- | :--- | :--- |
| `ConsumerInboxEntity.java` | `com.hyrrapp.modules.automation.entity` | JPA Entity for `outbox_consumer_inbox` table | Reused & leveraged with status enhancements (`COMPLETED`, `QUARANTINED`, `FAILED_PERMANENTLY`) |
| `ConsumerInboxRepository.java` | `com.hyrrapp.modules.automation.repository` | Spring Data JPA repository for inbox queries | Extended with operational paging methods (`findByStatusIn`, `findByTenantIdAndStatusIn`, `findByIdAndTenantId`) |
| `DefaultConsumerInboxService.java` | `com.hyrrapp.common.inbox` | 3-tier inbox deduplication and transaction coordinator | Enhanced with multi-status success recognition and poison pill error classification |
| `ConsumerInboxStatus.java` | `com.hyrrapp.common.inbox` | Lifecycle enum for inbox status | Enhanced to include `COMPLETED`, `QUARANTINED`, `FAILED_PERMANENTLY` |
| `AggregateOrderingGuard.java` | `com.hyrrapp.common.inbox` | Causal per-aggregate sequence validation | Reused for monotonic aggregate version verification across recruitment consumers |
| `EventSchemaValidator.java` | `com.hyrrapp.common.event.catalog` | Canonical CloudEvents envelope & schema validator | Integrated into consumer ingestion to prevent malformed or sensitive payload ingestion |
| `ReliableKafkaConsumerAdapter.java` | `com.hyrrapp.common.kafka` | Kafka message consumer wrapper with DLQ handoff | Reused as the transport layer adapter for asynchronous message reception |
| `RecruitmentCommunicationEventListener.java` | `com.hyrrapp.modules.recruitment.listener` | In-process interview communication listener | Retained for backward compatibility while introducing asynchronous consumer processing |

---

## 3. Structural Analysis & Gaps Identified

1. **Absence of Dedicated Recruitment Consumers**: Prior to Module 30, recruitment domain events (e.g. `JOB_OFFER_ACCEPTED`, `FINAL_HIRING_CONFIRMED`) were published to outbox tables, but no decoupled, idempotent consumers existed to project those events onto related modules (e.g., auto-staging onboarding prerequisites or updating candidate application timelines).
2. **Missing Failure Classification in Inbox Execution**: In earlier versions, any exception thrown by a consumer was recorded as `RETRY_PENDING` until retries exhausted to `DEAD_LETTER`. This burned retry budgets on obvious permanent errors (e.g. `IllegalArgumentException`, `ValidationException`).
3. **Lack of Operator Replay & Inspection API**: Operators had no REST endpoint to query quarantined recruitment events, inspect diagnostics, or safely trigger event replays.
4. **Monotonic Version Gap Enforcement**: When aggregate versions skipped ahead (e.g., expected version 2, received version 5), the system needed a formal rejection mechanism to prevent out-of-order aggregate corruption.

---

## 4. Architectural Reuse & Evolution Matrix

```mermaid
graph TD
    A[Module 29 Outbox Event] -->|Transport: Kafka / Spring Event| B[RecruitmentEventDispatcher]
    B --> C[RecruitmentConsumerCoordinator]
    C --> D[EventSchemaValidator & Tenant Guard]
    C --> E[AggregateOrderingGuard]
    C --> F[ConsumerInboxService - 3-Tier Deduplication]
    F -->|Atomic DB Tx| G[Concrete Recruitment Consumers]
    G --> G1[ApplicationLifecycleProjectionConsumer]
    G --> G2[OnboardingPrerequisiteConsumer]
    G --> G3[CommunicationTriggerConsumer]
    G --> G4[AuditProjectionConsumer]
```

By reusing `outbox_consumer_inbox` and extending `DefaultConsumerInboxService` and `ConsumerInboxRepository`, Module 30 avoids duplicate database tables or redundant idempotency frameworks, delivering a unified, highly optimized distributed event processing engine.
