# HirrApp Metrics & Distributed Tracing Architecture

## 1. Metrics Architecture (Spring Boot Actuator & Micrometer)

HirrApp utilizes **Micrometer** integrated with **Spring Boot Actuator** to collect, aggregate, and export dimensional runtime telemetry to Prometheus.

### 1.1 Decoupling Health Probes: Liveness vs. Readiness
To prevent cascading pod restarts during transient dependency degradations, HirrApp enforces strict probe separation:

| Probe Type | Actuator Endpoint | Responsibilities & Failure Modes |
|---|---|---|
| **Liveness Probe** | `/actuator/health/liveness` | Asserts that the JVM process is alive, threads are responsive, and memory is uncorrupted. **Never fails due to database or Redis unavailability**, preventing endless restart loops. |
| **Readiness Probe** | `/actuator/health/readiness` | Asserts that the pod is capable of serving live HTTP traffic. Fails if the primary PostgreSQL connection pool is exhausted or required migrations are pending. |
| **Dependency Health** | `/actuator/health` | Comprehensive health report including Redis, Kafka, and disk space. Degraded dependencies flag warnings without taking down unaffected endpoints. |

---

## 2. Low-Cardinality Metric Labeling Standards

To prevent high-cardinality explosions in Prometheus:
1. **URI Route Normalization**:
   - [UriTemplateNormalizer.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/metrics/UriTemplateNormalizer.java) normalizes raw URL paths into static templates before recording metrics.
   - Example: `/api/v1/jobs/10042` -> `/api/v1/jobs/{id}`.
2. **Forbidden Label Values**:
   - User IDs, email addresses, UUIDs, dynamic search query strings, and auth tokens are **strictly prohibited** in metric labels.

---

## 3. Core Metrics Catalog

| Metric Name | Type | Description | Alert Threshold |
|---|---|---|---|
| `hyrrapp_http_requests_total` | Counter | Total incoming HTTP requests partitioned by `method`, `route`, `status` | N/A |
| `hyrrapp_http_requests_duration_seconds` | Histogram | Request latency distribution buckets | P95 > 500ms for 5m |
| `hyrrapp_http_errors_total` | Counter | Server-side 5xx errors by status class | Fast burn rate > 14.4x |
| `hyrrapp_db_pool_active` | Gauge | Active HikariCP database connections | Pool utilization > 85% |
| `hyrrapp_db_pool_utilization_percent` | Gauge | HikariCP connection pool saturation percentage | > 85% for 2m |
| `hyrrapp_outbox_backlog` | Gauge | Number of unpublished events in `transactional_outbox` | > 100 for 5m |
| `hyrrapp_outbox_oldest_event_age_seconds`| Gauge | Age of oldest unpublished outbox event in seconds | > 60s for 5m |
| `hyrrapp_kafka_consumer_lag` | Gauge | Unprocessed messages across Kafka consumer groups | > 500 messages |
| `hyrrapp_jvm_heap_used_percent` | Gauge | JVM heap memory saturation percentage | > 90% for 5m |
| `hirr_billing_redis_fallback_active` | Gauge | Indicator (0 or 1) of whether Redis fallback is active | == 1 for 3m |

---

## 4. Distributed Tracing Architecture (OpenTelemetry)

HirrApp implements OpenTelemetry standards via [com.hyrrapp.common.observability.tracing](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/tracing/):

### 4.1 W3C TraceContext Propagation
Distributed tracing context is propagated across HTTP requests, internal microservices, and Kafka event envelopes using standard W3C headers:
* `traceparent`: `00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01`
  - `00`: Protocol version.
  - `4bf92f3577b34da6a3ce929d0e0e4736`: 128-bit Trace ID.
  - `00f067aa0ba902b7`: 64-bit Parent Span ID.
  - `01`: Trace flags (sampled).

### 4.2 Cross-Boundary Instrumentation
1. **Inbound HTTP Requests**: `CorrelationFilter` initiates server spans, links `traceparent`, and updates MDC.
2. **Outbound HTTP Calls**: `TracingClientHttpRequestInterceptor` injects `traceparent` and correlation headers into downstream requests.
3. **Asynchronous Kafka Events**: `KafkaTracePropagator` embeds trace context into event metadata, allowing consumer spans to seamlessly continue publisher traces.

### 4.3 Sampling & Privacy
* **Probabilistic Sampling**: Default sampling rate configured at 10% in production via [ProbabilisticSampler.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/tracing/ProbabilisticSampler.java) (100% for error requests).
* **Attribute Redaction**: Span attributes record high-level tags (`http.method`, `http.route`, `http.status_code`) while redacting request payloads and credentials.
