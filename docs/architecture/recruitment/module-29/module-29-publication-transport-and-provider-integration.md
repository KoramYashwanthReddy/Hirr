# Module 29: Publication Transport & Provider Integration

## 1. Transport Layer Isolation
`ReliableOutboxEventPublisher` decouples database transactions from network broker dispatch:
- Dispatch is executed **outside** the database transaction boundary.
- Database connection pools (`HikariCP`) are never exhausted by slow Kafka brokers, network timeouts, or network partitioning.
- If a transport call takes 3 seconds to fail, zero database row locks or transaction holds are active during that duration.

## 2. Pluggable Transport Abstraction
Publication is routed through the `OutboxKafkaPublisher` interface:
```java
public interface OutboxKafkaPublisher {
    CompletableFuture<SendResult<String, String>> publish(
        OutboxKafkaMessage message,
        Duration timeout
    );
}
```
- **Kafka Provider**: Serializes standard CloudEvents envelope with topic, partition key, and payload headers.
- **Enterprise Event Bus Provider**: Dispatches to in-process Spring ApplicationEvent listeners for monolith-internal consumers.
- **Webhook Enqueuer**: Delivers events to external partner webhooks configured in Module 28.

