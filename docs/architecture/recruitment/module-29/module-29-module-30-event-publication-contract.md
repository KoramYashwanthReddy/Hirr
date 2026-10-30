# Module 29: Upstream Contract for Module 30 (Event Publication & Integration)

## 1. Upstream Contract Overview
Module 29 establishes the durable outbox foundation for Module 30. Module 30 consumes these staged outbox events and manages high-throughput Kafka / Event Hub streaming, schema registry validations, and external partner webhook integration.

## 2. Guaranteed Outbox Invariants for Module 30
1. **Durable Row Guarantees**:
   - An event exists in `outbox_events` if and only if the underlying recruitment transaction committed successfully.
   - `status = 'PENDING'` indicates the event is ready for transport.
2. **Deterministic Partition Keying**:
   - Partition keys resolve to the aggregate ID string (`String.valueOf(aggregateId)`).
   - Module 30 can rely on partition keys to guarantee strict in-order processing per recruitment aggregate.
3. **Canonical Payload Deserialization**:
   - Payloads in `outbox_events.payload` conform strictly to the records defined in `com.hyrrapp.common.event.catalog.payload`:
     - `HiringDecisionEventPayload`
     - `JobOfferEventPayload`
     - `PreHireVerificationEventPayload`
     - `RecruitmentCommunicationEventPayload`

