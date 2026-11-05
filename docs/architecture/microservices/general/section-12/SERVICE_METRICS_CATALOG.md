# SERVICE METRICS CATALOG
## HirrApp Production Telemetry & Prometheus Metric Specifications

**Module:** 24 — Metrics, Health & SLO Instrumentation  
**Standard:** OpenMetrics / Prometheus / Micrometer Standard  

---

### 1. HTTP Ingress & API Gateway Metrics

| Metric Name | Type | Unit | Bounded Dimensions (Tags) | Description |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.http.requests.total` | Counter | requests | `method`, `uri`, `status_class`, `outcome` | Total HTTP requests processed by HirrApp services. |
| `hyrrapp.http.requests.duration` | Timer | seconds | `method`, `uri`, `status_class`, `outcome` | Latency distribution and duration of HTTP requests. |
| `hyrrapp.http.errors.total` | Counter | errors | `method`, `uri`, `status_class`, `outcome` | Total HTTP 4xx and 5xx error responses. |

*Cardinality Rule:* `uri` tag is strictly normalized via `UriTemplateNormalizer` (UUIDs replaced with `{uuid}`, numbers with `{id}`, static assets with `/static/**`).

---

### 2. JVM & Process Runtime Metrics

| Metric Name | Type | Unit | Bounded Dimensions | Description |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.jvm.heap.used.percent` | Gauge | percent | None | Current heap memory usage as percentage of maximum. |
| `hyrrapp.jvm.threads.live.count` | Gauge | threads | None | Total active live threads in the JVM. |
| `hyrrapp.system.load.average` | Gauge | load | None | System CPU load average over the last 1 minute. |
| `process.uptime` | Gauge | seconds | None | Time elapsed since the JVM process started. |

---

### 3. Database Connection Pool Metrics (HikariCP Zero-SQL)

| Metric Name | Type | Unit | Bounded Dimensions | Description |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.db.pool.active` | Gauge | connections | None | Active database connections leased by application threads. |
| `hyrrapp.db.pool.idle` | Gauge | connections | None | Established idle connections ready in the pool. |
| `hyrrapp.db.pool.max` | Gauge | connections | None | Maximum configured connection pool capacity. |
| `hyrrapp.db.pool.pending` | Gauge | threads | None | Threads blocked awaiting an available database connection. |
| `hyrrapp.db.pool.utilization.percent` | Gauge | percent | None | Connection pool saturation percentage (`active / max * 100`). |

---

### 4. Redis & Distributed Cache Metrics

| Metric Name | Type | Unit | Bounded Dimensions | Description |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.redis.operations.total` | Counter | operations | `operation`, `status` | Total Redis commands executed. |
| `hyrrapp.redis.operations.duration` | Timer | seconds | `operation` | Execution latency of Redis commands. |
| `hyrrapp.redis.operations.failures` | Counter | failures | `operation`, `error_type` | Redis operation failures and timeout counts. |
| `hyrrapp.redis.cache.hits` | Counter | hits | `cache` | Cache hit count partitioned by cache region. |
| `hyrrapp.redis.cache.misses` | Counter | misses | `cache` | Cache miss count partitioned by cache region. |
| `hyrrapp.redis.fallback.memory.total` | Counter | operations | `operation` | Operations degraded to in-memory fallback on Redis outage. |

---

### 5. Apache Kafka Platform Metrics

| Metric Name | Type | Unit | Bounded Dimensions | Description |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.kafka.producer.published.total` | Counter | messages | `topic`, `status` | Total messages successfully published to Kafka brokers. |
| `hyrrapp.kafka.producer.duration` | Timer | seconds | `topic` | Time elapsed awaiting broker acknowledgment. |
| `hyrrapp.kafka.producer.errors.total` | Counter | errors | `topic`, `error_type` | Kafka producer dispatch errors and timeouts. |
| `hyrrapp.kafka.consumer.processed.total` | Counter | messages | `consumer`, `topic`, `status` | Messages processed by asynchronous Kafka consumers. |
| `hyrrapp.kafka.consumer.duration` | Timer | seconds | `consumer`, `topic` | Consumer handler processing duration. |
| `hyrrapp.kafka.consumer.errors.total` | Counter | errors | `consumer`, `topic`, `error_type` | Consumer business processing failures. |
| `hyrrapp.kafka.consumer.dlq.total` | Counter | messages | `consumer`, `topic` | Poison messages routed to paired `.dlq` dead-letter topics. |

---

### 6. Transactional Outbox & Consumer Inbox Metrics

| Metric Name | Type | Unit | Bounded Dimensions | Description |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.outbox.backlog` | Gauge | events | None | Unpublished events pending in transactional outbox. |
| `hyrrapp.outbox.oldest_event_age_seconds` | Gauge | seconds | None | Age of the oldest unpublished outbox event. |
| `hyrrapp.outbox.dispatched.total` | Counter | events | `event_type`, `outcome` | Total outbox events published to Kafka/event bus. |
| `hyrrapp.outbox.retries.total` | Counter | retries | `event_type` | Transient outbox publish retry attempts. |
| `hyrrapp.outbox.quarantine.total` | Counter | events | `event_type`, `reason` | Outbox events quarantined to DEAD_LETTER status. |
| `hyrrapp.inbox.received.total` | Counter | events | `consumer`, `event_type` | Ingress domain events received by consumer inbox. |
| `hyrrapp.inbox.processed.total` | Counter | events | `consumer`, `event_type` | Successfully executed inbox transactions. |
| `hyrrapp.inbox.duplicate.total` | Counter | events | `consumer`, `outcome` | Suppressed duplicate deliveries (already processed/active lease). |
| `hyrrapp.inbox.ordering.violation.total`| Counter | events | `consumer`, `violation` | Sequence gaps or stale versions intercepted by ordering guard. |
| `hyrrapp.inbox.failure.total` | Counter | failures | `consumer`, `type` | Inbox execution failures (retry_pending vs dead_letter). |
| `hyrrapp.inbox.dlq.total` | Counter | events | `consumer`, `topic` | Events durably handed off to dead letter topics. |
