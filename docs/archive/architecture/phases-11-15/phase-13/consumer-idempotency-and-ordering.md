# Module 13 — Consumer-Side Idempotency & Event Ordering

## 1. Stable Event Identity & Consumer Deduplication Ownership

Every outgoing event carries a stable UUID `event_id` generated at the moment the outbox record is created in the producer's database transaction. This `event_id` is never regenerated across publisher retries, lease recoveries, or operator replays.

Each consuming boundary owns its deduplication table within its own database:
1. **Core Platform / Recruitment Consumers**: [`DefaultConsumerInboxService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/DefaultConsumerInboxService.java) backed by `outbox_consumer_inbox` (`uk_consumer_inbox_event_consumer (event_id, consumer_name)`).
2. **Notification Service (`hyrrapp-notification-service`)**: [`NotificationConsumerInboxCoordinator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationConsumerInboxCoordinator.java) backed by `notification_consumer_inbox` (`uk_notif_inbox_event_consumer (event_id, consumer_name)`) and secondary `notifications.idempotency_key` (`uk_notifications_idempotency`).
3. **Recommendation, Search, and Governance Services**: Own `InboxEvent` (`hyrrapp-recommendation-service`), `SearchInboxEvent` (`hyrrapp-search-service`), and `GovernanceInboxEvent` (`hyrrapp-governance-service`).

Because uniqueness is scoped to `(event_id, consumer_name)`, two independent consumers (e.g., `hyrrapp-notification-service.domain-event-consumer` and `hyrrapp-billing-service.subscription-consumer`) can each process the same `event_id` once without colliding.

---

## 2. Atomic Consumer Processing & Crash Recovery

When [`DefaultConsumerInboxService.executeTransactional`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/DefaultConsumerInboxService.java#L213-L264) or [`NotificationConsumerInboxCoordinator.executeIdempotently`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationConsumerInboxCoordinator.java#L44-L132) processes an event:
1. **Claim Phase**: Checks `(event_id, consumer_name)`.
   - If `status == PROCESSED`: suppresses duplicate execution and returns `Optional.empty()`.
   - If `status == PROCESSING` with an unexpired `lease_until`: rejects concurrent duplicate worker execution.
   - If new (or `RETRY_PENDING` / expired lease): inserts/updates the inbox row in `PROCESSING` status with a 5-minute lease (`lease_until`). Concurrent insert races are caught by `DataIntegrityViolationException` on the unique constraint.
2. **Atomic Business Execution**: Invokes `businessAction.get()` inside `@Transactional(propagation = Propagation.REQUIRED)` and transitions the inbox row to `PROCESSED` (`processed_at = now`, `lease_until = null`) in the same database transaction.
3. **Failure & Lease Recovery**:
   - If `businessAction` throws a runtime exception, the inbox status is updated to `RETRY_PENDING` (or `DEAD_LETTER` after max retries, or `QUARANTINED` for non-retryable `IllegalArgumentException` / `ValidationException`).
   - Abandoned `PROCESSING` claims from crashed consumer workers whose `lease_until < now` are reclaimed to `RETRY_PENDING` by `recoverStaleProcessingClaims` / `recoverExpiredLeases`.

---

## 3. Broker Acknowledgement Ordering

[`ReliableKafkaConsumerAdapter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/kafka/ReliableKafkaConsumerAdapter.java) invokes `ConsumerAcknowledgment.acknowledge()` **only after**:
- The consumer inbox transaction has committed `PROCESSED` (or confirmed `ALREADY_PROCESSED`), OR
- A permanently failed event has been durably written to the dead-letter publisher (`DeadLetterPublisher`). If DLQ publication fails, offset acknowledgement is strictly withheld so the record is not lost.

---

## 4. Per-Aggregate Event Ordering

- **Partition Routing**: [`OutboxTopicResolver.resolvePartitionKey`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/OutboxTopicResolver.java) extracts `String.valueOf(outboxEvent.getAggregateId())` as the Kafka partition key so all events for the same aggregate (`JOB_APPLICATION`, `JOB_OFFER`, `HIRING_DECISION`, `INTERVIEW`) route to the same partition while independent aggregates process in parallel.
- **Consumer-Side Sequence Guard**:
  - [`AggregateOrderingGuard`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/AggregateOrderingGuard.java) (in `hyrrapp-common` / monolith) and [`NotificationConsumerInboxCoordinator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationConsumerInboxCoordinator.java) track `aggregate_version` per `(consumer_name, aggregate_id)`.
  - Stale or out-of-order deliveries (`incomingVersion <= highestProcessedVersion`) are safely suppressed without overwriting newer business state.

