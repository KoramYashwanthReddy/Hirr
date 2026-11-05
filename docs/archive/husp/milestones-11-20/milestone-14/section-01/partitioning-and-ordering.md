# Module 14 — Partitioning, Keys, and Event Ordering

## 1. Partitioning Strategy
Kafka guarantees total ordering of messages **only within a single partition**. Messages across different partitions are consumed concurrently with non-deterministic arrival sequences.

For search index synchronization, we require:
1. All mutations to a specific business aggregate (`JobPosting #36`) must be processed in the exact sequence they occurred.
2. High-throughput distribution across multiple worker threads and partitions without creating tenant hotspots.

---

## 2. Partition Key Specification
Implemented in [`HuspKafkaKeyBuilder.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/search/kafka/HuspKafkaKeyBuilder.java):

```java
String partitionKey = HuspKafkaKeyBuilder.buildPartitionKey(tenantId, aggregateId);
// Result: "<tenantId>:<aggregateId>" (e.g., "1001:36")
```

### 2.1 Why Not Use Tenant ID Alone?
* **Extreme Hotspot Risk**: If `tenantId` alone were the partition key, all jobs, candidates, and content for a large enterprise customer (e.g. Acme Corp with 50,000 jobs) would route to a single partition, starving that partition while other partitions idle.
* **Lack of Per-Entity Parallelism**: Independent jobs for the same tenant could not be processed concurrently by multiple workers.

### 2.2 Why Not Use Aggregate ID Alone?
* While `aggregateId` alone distributes evenly, prefixing with `tenantId` provides immediate multi-tenant namespace isolation, visual debugging clarity, and prevents hash collision across entities in multi-tenant contexts.

### 2.3 Hotspot Mitigation and Uniform Hashing
* Kafka's default partitioner applies murmur2 hash on the UTF-8 bytes of `"<tenantId>:<aggregateId>"`.
* Because aggregate IDs are monotonically incrementing IDs or UUIDs, the hash distribution across $N$ partitions is uniform.

---

## 3. Event Ordering vs. Database Commit Ordering

* **Intra-Partition Ordering**: Because all events for `1001:36` share the same partition key, Kafka's partitioner maps them to the exact same partition. Kafka strictly preserves the order of append within that partition.
* **Monotonic Sequence Enforcement**:
  Each event carries `aggregateVersion`:
  * Create: `version = 0`
  * Update: `version = 1`
  * Publish: `version = 2`
  * Archive: `version = 3`
* **Handling Out-of-Order / Re-Delivery in Module 15**:
  Downstream workers in Module 15 will use `aggregateVersion` to perform optimistic external version checks against OpenSearch (`version_type=external_gte`). If a delayed or duplicate event with version $V \le V_{indexed}$ arrives, OpenSearch drops it, preventing stale state overwrites.

---

## 4. Partition Scaling Considerations
* Increasing partition counts on a live topic changes the murmur2 modulo calculation ($hash \% N_{partitions}$), which can cause subsequent events for an existing aggregate to map to a different partition.
* **Operational Rule**: Topic partitions should be sized appropriately upfront (e.g. 3 to 12 partitions per search topic) based on expected throughput. If partition count must change, it must be coordinated with a full drain of the topic.

