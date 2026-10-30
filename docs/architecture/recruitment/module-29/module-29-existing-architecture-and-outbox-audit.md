# Module 29: Existing Architecture & Transactional Outbox Infrastructure Audit

## 1. Executive Summary & Architectural Overview
HirrApp operates as an enterprise modular monolith implemented with Spring Boot 3.4.1 / Spring Boot 4.x on Java 21, backed by PostgreSQL 16 and Redis 7. Prior to Module 29, outbox capabilities were established in `com.hyrrapp.modules.automation` for identity, jobs, applications, dynamic forms, and billing. Module 29 audits and extends this shared transactional outbox infrastructure to encompass canonical recruitment events across hiring decisions (Module 24), job offers (Modules 25 & 26), pre-hire verification (Module 27), and recruitment communications (Module 28).

In strict adherence to architectural directives:
- **No Duplicate Outbox**: No competing outbox table or secondary event dispatcher was introduced. All recruitment domain events are recorded to the authoritative `outbox_events` table via `TransactionalOutboxService`.
- **Atomic Participation**: Event recording uses `Propagation.REQUIRED`, binding event emission directly to PostgreSQL ACID transactions.

## 2. Infrastructure Inventory & Reuse Audit

| Component | Fully Qualified Name | Role in Module 29 | Audit Finding & Action |
| :--- | :--- | :--- | :--- |
| `OutboxEvent` | `com.hyrrapp.modules.automation.entity.OutboxEvent` | Shared Entity | Contains `claimToken`, `claimUntil`, `tenantId`, `correlationId`, `causationId`. Fully reused without destructive changes. |
| `OutboxStatus` | `com.hyrrapp.modules.automation.enums.OutboxStatus` | Lifecycle States | Provides `PENDING`, `PROCESSING`, `PROCESSED`, `FAILED`, `DEAD_LETTER`. Authoritative state machine reused. |
| `OutboxEventRepository`| `com.hyrrapp.modules.automation.repository.OutboxEventRepository` | Data Access | Reused batch querying, lease expiration checks, and token-fenced update queries. |
| `TransactionalOutboxService` | `com.hyrrapp.modules.automation.service.TransactionalOutboxService` | In-Tx Recorder | Reused `recordEvent` with `Propagation.REQUIRED` for atomic recording inside recruitment transactions. |
| `ReliableOutboxEventPublisher` | `com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher` | Background Relay | Reused safe batch claiming, transport dispatch outside DB lock, exponential backoff, and dead-letter routing. |
| `OutboxTopicResolver` | `com.hyrrapp.modules.automation.service.OutboxTopicResolver` | Topic & Partition Mapping | Extended with canonical recruitment event mappings to prevent `UnmappedEventTopicException`. |
| `EventType` | `com.hyrrapp.modules.automation.enums.EventType` | Event Types | Extended with 15 canonical recruitment domain event types. |

## 3. Discovered Gaps & Resolved Extensions
1. **Unmapped Recruitment Topics**: Previous topic registry lacked mappings for `hyrrapp.recruitment.*`, causing immediate failure if recruitment events were dispatched. Added explicit topic mappings for decisions, offers, pre-hire, and communications.
2. **Missing Recruitment Event Types**: Added 15 recruitment event enum constants in `EventType.java`.
3. **Decoupled Domain Service Integration**: Injected `ObjectProvider<TransactionalOutboxService>` into the 5 core recruitment domain services to preserve modularity, backward compatibility, and avoid circular dependencies.

