# Module 29: Event Ordering & Aggregate Consistency

## 1. Aggregate-Level Event Ordering
In recruitment workflows, strict causal ordering is mandatory:
- An offer cannot be accepted before it is generated and delivered.
- A candidate cannot be confirmed as hired before pre-hire checks are initiated.

HirrApp achieves causal ordering through two complementary mechanisms:
1. **Per-Aggregate Partition Keying**:
   - `OutboxTopicResolver.resolvePartitionKey(event)` returns `String.valueOf(event.getAggregateId())`.
   - All events for an application, decision, offer, or pre-hire workflow map to the **same Kafka partition**.
   - Within a partition, Kafka guarantees strict FIFO consumer delivery.
2. **Optimistic Versioning (`aggregateVersion`)**:
   - Outbox rows record the aggregate's JPA entity `@Version`.
   - Consumers can detect out-of-order deliveries and re-queue messages if `event.version > expected.version + 1`.

## 2. Cross-Aggregate Causal Tracing
Each outbox record persists:
- `correlationId`: Propagated from HTTP headers (e.g., `X-Correlation-ID`) across the entire candidate journey.
- `causationId`: The `eventId` of the upstream event that triggered this downstream action.

