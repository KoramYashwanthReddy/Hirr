# AGGREGATE EVENT ORDERING POLICY

## HirrApp | Production-Grade Microservices Migration

**Document:** Architecture Specification  
**Module:** 21 — Consumer Inbox, Idempotency & Ordering  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  

---

## 1. Ordering Realities in Distributed Systems

1. **Partition-Level FIFO Ordering:** Kafka guarantees strict FIFO ordering **only within a single partition**. Across multiple partitions, there is no global ordering guarantee.
2. **Authoritative Aggregate Partition Keys:** As established in Module 20, all domain topics are keyed by their authoritative aggregate entity ID:
   - `hyrrapp.identity.user.v1` -> Key: `userId`
   - `hyrrapp.company.organization.v1` -> Key: `companyId`
   - `hyrrapp.job.posting.v1` -> Key: `jobId`
   - `hyrrapp.application.submission.v1` -> Key: `applicationId`
   - `hyrrapp.billing.subscription.v1` -> Key: `subscriptionId`
3. **Single Partition Hashing:** Because all events for aggregate instance `X` share key `X`, Kafka's murmur2 partitioner guarantees they land on the same partition and arrive at the consumer in transmission order.

---

## 2. Monotonic Aggregate Version Guard

Even with partition-level FIFO order, consumer retries, parallel consumers, or redeliveries can cause out-of-order execution if not guarded.

Module 21 introduces `AggregateOrderingGuard`:

```java
public record AggregateOrderingResult(
        Status status,
        Long expectedVersion,
        Long incomingVersion,
        String message
) {
    public enum Status {
        CONTIGUOUS_VALID,        // Execute normally
        DUPLICATE_STALE,         // Suppress: incoming <= highest processed
        SEQUENCE_GAP_DETECTED,   // Halt/quarantine: incoming > highest processed + 1
        NO_SEQUENCE_SPECIFIED    // Contract unversioned: fall back to partition FIFO
    }
}
```

### Ordering Decision Matrix:

```
+----------------------------------------------------------------------------------------------------+
| Incoming Event: AggregateId = "job-99", IncomingVersion = V_in                                     |
| Authoritative DB Query: MAX(aggregate_version) for (consumer, "job-99") = V_highest              |
+----------------------------------------------------------------------------------------------------+
                                                  |
           +--------------------------------------+-------------------------------------+
           |                                      |                                     |
           v                                      v                                     v
    [V_in <= V_highest]               [V_in == V_highest + 1]                 [V_in > V_highest + 1]
           |                                      |                                     |
           v                                      v                                     v
  DUPLICATE_STALE                         CONTIGUOUS_VALID                       SEQUENCE_GAP_DETECTED
  - Event is superseded                   - Monotonic continuity confirmed       - Predecessor event missing
  - Suppress business mutation            - Claim execution & mutate state       - Raise alert / quarantine
  - Acknowledge offset                    - Mark PROCESSED                       - Reject out-of-order write!
```
