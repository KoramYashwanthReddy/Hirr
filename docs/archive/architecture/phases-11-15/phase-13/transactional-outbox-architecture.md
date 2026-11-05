# Module 13 — Transactional Outbox & Durable Event Processing Architecture

## 1. Initial Repository Findings & Event-Publication Inventory

Before modifying any code, the repository was audited across the monolithic host (`src/main/java/com/hyrrapp`) and the extracted microservices (`services/*`). The existing event-publication mechanisms were classified as follows:

| Service / Boundary | Outbox / Inbox Tables | Implementation Classes | Classification |
| :--- | :--- | :--- | :--- |
| **Core Platform / Recruitment Host (`src/main/java/com/hyrrapp`)** | `outbox_events`, `outbox_consumer_inbox` | [`TransactionalOutboxService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java), [`ReliableOutboxEventPublisher`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/ReliableOutboxEventPublisher.java), [`DefaultConsumerInboxService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/DefaultConsumerInboxService.java), [`DefaultOutboxKafkaPublisher`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/DefaultOutboxKafkaPublisher.java) | **Existing Transactional Outbox + Durable Consumer Inbox** (Database-backed polling relay with lease tokens, Kafka acknowledgement verification, exponential backoff, and DLQ quarantine) |
| **Notification Service (`services/hyrrapp-notification-service`)** | `notification_consumer_inbox` | [`NotificationConsumerInbox`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/NotificationConsumerInbox.java), [`NotificationConsumerInboxCoordinator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationConsumerInboxCoordinator.java), [`NotificationDomainEventConsumer`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationDomainEventConsumer.java) | **Service-Owned Durable Consumer Inbox** (Enforces `uk_notif_inbox_event_consumer`, per-aggregate monotonic sequence checking, and lease recovery) |
| **Interview Service (`services/hyrrapp-interview-service`)** | `interview_outbox_events` | [`InterviewOutboxEvent`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-interview-service/src/main/java/com/hyrrapp/interview/entity/InterviewOutboxEvent.java), [`InterviewOutboxEventRepository`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-interview-service/src/main/java/com/hyrrapp/interview/repository/InterviewOutboxEventRepository.java) | **Service-Owned Transactional Outbox** |
| **Messaging Service (`services/hyrrapp-messaging-service`)** | `messaging_outbox_events` | [`MessagingOutboxEvent`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-messaging-service/src/main/java/com/hyrrapp/messaging/entity/MessagingOutboxEvent.java), [`MessagingOutboxPublisher`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-messaging-service/src/main/java/com/hyrrapp/messaging/service/MessagingOutboxPublisher.java) | **Service-Owned Transactional Outbox** (`Propagation.REQUIRED`) |
| **Social Service (`services/hyrrapp-social-service`)** | `social_outbox_events` | [`SocialOutboxEvent`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-social-service/src/main/java/com/hyrrapp/social/entity/SocialOutboxEvent.java), [`SocialEventPublisher`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-social-service/src/main/java/com/hyrrapp/social/service/SocialEventPublisher.java) | **Service-Owned Transactional Outbox** |

---

## 2. Architecture Decision Record (ADR): Database-Backed Polling Outbox vs. CDC

- **Decision**: Retain and harden the **PostgreSQL-backed Transactional Outbox with a Bounded Lease-Claiming Polling Publisher** ([`ReliableOutboxEventPublisher`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/ReliableOutboxEventPublisher.java)) paired with **Service-Owned Durable Consumer Inboxes** ([`DefaultConsumerInboxService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/DefaultConsumerInboxService.java) and [`NotificationConsumerInboxCoordinator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationConsumerInboxCoordinator.java)).
- **Rationale**:
  1. **Zero Unverified Infrastructure Sprawl**: Requires no external Debezium/Kafka Connect CDC cluster while supporting both Kafka transport (`OutboxKafkaPublisher`) and in-process/enterprise event bus bridges (`EnterpriseEventBus`).
  2. **Strict Local Transaction Atomicity**: Each service writes to its own outbox table (`outbox_events`, `interview_outbox_events`, `messaging_outbox_events`, `social_outbox_events`) within its own `PlatformTransactionManager` (`Propagation.REQUIRED`). No distributed two-phase commit (2PC) across service databases is used.
  3. **Explicit Lease Fencing & Crash Recovery**: Concurrent workers claim bounded batches (`DEFAULT_BATCH_SIZE = 25`) using unique `claim_token` UUIDs and 30-second leases (`claim_until`), releasing the database connection before performing network I/O.

---

## 3. Business Workflows Recording Events Atomically

| Workflow | Authoritative Owner | Entity Updated | Outbox Service / Method | Event Type & Version | Destination Topic |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Job Application Submission & Stage Transitions** | Recruitment / Application Module | `JobApplication` | `TransactionalOutboxService.recordEnvelope` (`Propagation.REQUIRED`) | `job_application.submitted`, `application.stage.changed` (`v1`) | `hyrrapp.application.pipeline.v1` |
| **Hiring Decision Recording & Approval** | Recruitment Module (`HiringDecisionEngineImpl`) | `HiringDecision` | `TransactionalOutboxService.recordEvent` (`Propagation.REQUIRED`) | `HIRING_DECISION_RECORDED`, `HIRING_DECISION_APPROVED` (`v1`) | `hyrrapp.recruitment.decisions.v1` |
| **Job Offer Lifecycle** | Recruitment Module | `JobOffer` | `TransactionalOutboxService.recordEnvelope` (`Propagation.REQUIRED`) | `job.offer.generated`, `job.offer.delivered`, `job.offer.accepted` (`v1`) | `hyrrapp.recruitment.offers.v1` |
| **Subscription & Billing Transitions** | Billing Module | `Subscription` / `Payment` | `TransactionalOutboxService.recordEvent` (`Propagation.REQUIRED`) | `SUBSCRIPTION_ACTIVATED`, `PAYMENT_CONFIRMED` (`v1`) | `hyrrapp.billing.lifecycle.v1` |
| **Messaging Thread Events** | `hyrrapp-messaging-service` | `Message` | `MessagingOutboxPublisher.publishEvent` (`Propagation.REQUIRED`) | `MESSAGE_SENT` (`v1`) | `hyrrapp.messaging.events.v1` |

---

## 4. Guarantees & Explicit Limitations

- **Guaranteed**:
  - **Atomic Recording**: A business state mutation and its corresponding `OutboxEvent` commit or roll back together in the same local database transaction.
  - **At-Least-Once Publication**: Committed outbox events are retried with exponential backoff and reclaimed after worker crashes until broker acknowledgement is confirmed or retries are exhausted (`DEAD_LETTER`).
  - **Idempotent Local Consumer Mutation**: Consumers using `DefaultConsumerInboxService` or `NotificationConsumerInboxCoordinator` enforce unique `(event_id, consumer_name)` constraints and commit business state changes + `PROCESSED` inbox status in the same local transaction.
- **Explicitly Not Claimed (Limitations)**:
  - **Not Globally "Exactly-Once" Across External Side Effects**: When a consumer triggers an external network side effect (e.g., sending an SMTP email or outbound webhook) and crashes before committing its local transaction, the external call may be repeated on retry unless the downstream provider enforces idempotency keys.

