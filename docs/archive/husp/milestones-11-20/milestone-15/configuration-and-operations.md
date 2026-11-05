# Module 15 — Configuration, Operations, and Observability Guide

## 1. Externalized Configuration Reference
Ingestion consumer properties are bound via prefix `hyrrapp.search.ingestion` ([`SearchIngestionConsumerProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/ingestion/SearchIngestionConsumerProperties.java)):

| Property | Default Value | Environment Override Variable | Operational Purpose |
| :--- | :--- | :--- | :--- |
| `enabled` | `true` | `HUSP_SEARCH_INGESTION_ENABLED` | Feature flag to safely enable/disable consumers per environment. |
| `bootstrap-servers` | `localhost:9094` | `SPRING_KAFKA_BOOTSTRAP_SERVERS` | Kafka cluster broker bootstrap connection string. |
| `group-id` | `husp-search-ingestion-v1` | `HUSP_SEARCH_INGESTION_GROUP_ID` | Consumer group ID for partition assignment and offset tracking. |
| `auto-offset-reset` | `earliest` | `HUSP_SEARCH_INGESTION_OFFSET_RESET`| Offset reset strategy when joining a new topic or partition. |
| `concurrency` | `1` | `HUSP_SEARCH_INGESTION_CONCURRENCY` | Concurrent listener threads per topic. |
| `max-poll-records` | `50` | `HUSP_SEARCH_INGESTION_MAX_POLL` | Maximum batch size pulled per consumer poll. |
| `max-retry-attempts` | `3` | `HUSP_SEARCH_INGESTION_MAX_RETRIES` | Max retries for transient failures before container escalation. |
| `backoff-interval-ms`| `1000` | `HUSP_SEARCH_INGESTION_BACKOFF_MS` | Delay between retry attempts. |
| `enable-dlt-routing` | `true` | `HUSP_SEARCH_INGESTION_DLT_ENABLED`| Forward poison/unparseable events to Dead-Letter Topics. |
| `shutdown-timeout-ms`| `10000` | `HUSP_SEARCH_INGESTION_SHUTDOWN_MS`| Graceful shutdown timeout in milliseconds. |

---

## 2. Operational Metrics and Telemetry
Implemented in [`SearchIngestionMetrics.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/ingestion/SearchIngestionMetrics.java) integrating with Micrometer / Prometheus:

* **`husp.search.ingestion.received`**: Counter of incoming messages tagged by `domain`.
* **`husp.search.ingestion.indexed`**: Counter of successful document index writes tagged by `domain`.
* **`husp.search.ingestion.deleted`**: Counter of successful document deletions tagged by `domain`.
* **`husp.search.ingestion.skipped`**: Counter of skipped events tagged by `domain` and `reason` (`duplicate`, `ineligible_*`, `stale`).
* **`husp.search.ingestion.failed`**: Counter of processing exceptions tagged by `domain` and `category`.
* **`husp.search.ingestion.dlt`**: Counter of quarantined messages sent to Dead-Letter Topics.
* **`husp.search.ingestion.duration`**: Timer measuring end-to-end event processing latency.

---

## 3. Operational Health and Diagnostics
* **Kafka Consumer Lag**: Monitored via Spring Boot Actuator metrics (`spring.kafka.consumer.lag`). A sustained increase in consumer lag indicates ingestion worker bottlenecks or OpenSearch cluster pressure.
* **DLT Topic Depth**: Alert triggered if messages arrive on `husp.events.*.dlt`, indicating schema drift or malformed upstream publishers.

