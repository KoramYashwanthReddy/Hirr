# Module 14 — Producer Reliability and Durability Configuration

## 1. Producer Durability Standards
In enterprise search systems, data loss between the business database and the search index results in silent divergence and missing search results. HUSP producer configuration enforces strict zero-data-loss durability standards.

Implemented in [`JobSearchKafkaProducerConfig.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-jobs-service/src/main/java/com/hyrrapp/jobs/kafka/JobSearchKafkaProducerConfig.java) and [`JobSearchKafkaProducerProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-jobs-service/src/main/java/com/hyrrapp/jobs/kafka/JobSearchKafkaProducerProperties.java).

---

## 2. Configuration Settings Matrix

| Property | Value | Operational Purpose |
| :--- | :--- | :--- |
| `acks` | `all` (`-1`) | Requires all in-sync replicas (ISR) to acknowledge the write before returning success. Prevents data loss during broker leader failover. |
| `enable.idempotence` | `true` | Assigns Producer ID (PID) and sequence numbers to ensure each message batch is written exactly once to the broker log, preventing duplicate records from transient network retries. |
| `retries` | `2147483647` (`Integer.MAX_VALUE`) | Allows producer to retry transient errors indefinitely until `delivery.timeout.ms` expires. |
| `delivery.timeout.ms` | `120000` (120s) | Upper bound on total time to report success or failure after `send()` is invoked. |
| `request.timeout.ms` | `30000` (30s) | Maximum time the producer waits for a broker response to a single network request. |
| `max.in.flight.requests.per.connection` | `5` | Maximum unacknowledged requests. When idempotence is enabled, Kafka guarantees in-order delivery with values up to 5. |
| `compression.type` | `snappy` | Compresses batches to minimize network bandwidth and disk I/O while maintaining low CPU overhead. |
| `batch.size` | `16384` (16 KB) | Maximum batch size in bytes. |
| `linger.ms` | `10` | Delays sends up to 10ms to allow concurrent threads to coalesce records into larger compressed batches. |
| `key.serializer` | `StringSerializer` | UTF-8 String serialization for partition keys. |
| `value.serializer` | `StringSerializer` | UTF-8 String serialization for JSON payloads. |

---

## 3. Outbox Publisher Reliability Invariants

The outbox-to-Kafka publisher ([`JobSearchOutboxPublisher.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-jobs-service/src/main/java/com/hyrrapp/jobs/kafka/JobSearchOutboxPublisher.java)) enforces:

### 3.1 Strict Broker Delivery Confirmation
* Invoking `kafkaTemplate.send()` initiates an asynchronous network call returning `CompletableFuture<SendResult>`.
* The publisher explicitly blocks on `future.get(requestTimeoutMs, TimeUnit.MILLISECONDS)`.
* **Zero False Published State**: Under NO circumstances is an outbox record marked `PUBLISHED` prior to receiving the broker `SendResult` containing verified partition and offset metadata.

### 3.2 Transient Failure Handling
* If the broker call times out or throws an exception (e.g. `BrokerNotAvailableException`), the outbox record:
  * Remains in `PENDING` status.
  * Increments `retryCount`.
  * Records the truncated exception message in `error_message`.
  * Leaves `published_at` strictly `NULL`.
* The event will be re-attempted on the next poll cycle.

### 3.3 Poison Pill and Exhausted Retry Routing
* When `retryCount >= maxPublishRetries` (default: 5):
  * The event status transitions to `FAILED`.
  * The publisher automatically forwards the record to the Dead-Letter Topic (`husp.events.jobs.v1.dlt`).
  * Attaches diagnostic headers: `X-DLT-Reason`, `X-Original-Topic`, `X-Event-ID`, `X-Tenant-ID`.
  * Saves state in PostgreSQL for operational alerting and operator triage.

