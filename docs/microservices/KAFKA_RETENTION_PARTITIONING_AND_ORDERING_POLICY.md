# KAFKA RETENTION, PARTITIONING & ORDERING POLICY

## Module 20: Partitioning Strategy, Key Selection & Retention Rules

---

## 1. Message Key & Ordering Strategy

* **Per-Aggregate Ordering:** Kafka guarantees strict FIFO ordering within each topic partition.
* **Partition Key Selection:** Every domain event must specify a stable aggregate ID as its message key:
  - Jobs: `jobId`
  - Applications: `applicationId`
  - Interviews: `interviewId`
  - Companies: `companyId`
  - Users: `userId`
* **Hot Partition Prevention:** High-cardinality aggregate IDs ensure even hashing across partitions while strictly preserving causal ordering for each individual aggregate.

---

## 2. Retention Standards

* **Standard Domain Topics:** 7 Days (`604,800,000` ms). Provides ample recovery window for downstream consumer outages and replay.
* **Dead-Letter Topics (`.dlq`):** 30 Days (`2,592,000,000` ms). Extended retention for manual diagnosis, operational investigation, and controlled operator replay.
* **Cleanup Policy:** `delete` (time-based rolling log segment pruning).\n