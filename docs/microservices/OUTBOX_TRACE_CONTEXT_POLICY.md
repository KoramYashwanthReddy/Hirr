# Outbox Trace Context Policy

### 1. Transactional Decoupling & Context Persistence
In HirrApp's transactional outbox model (Modules 18-19):
1. **At Event Creation:** Business changes and outbox records commit atomically in the same local DB transaction.
2. **Context Retention:** `correlation_id` and `causation_id` are stored directly in the `outbox_events` table.
3. **At Relay Time:** `ReliableOutboxEventPublisher` reads the outbox record, resolves active or stored trace context, and populates `traceHeaders` before dispatching to Kafka transport.

### 2. Compatibility with Legacy Records
* Outbox records created before Module 23 that lack explicit trace context are automatically assigned a fresh W3C trace context upon relay publication.
* Under no circumstances does a missing or malformed trace header cause an outbox publishing sweep to fail or skip business events.\n