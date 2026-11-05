# PHASE D — METRICS CATALOG & LOW-CARDINALITY OBSERVABILITY

## 1. Metrics Architecture & Principles

HirrApp uses **Micrometer Core** with the standard Spring Boot Actuator `/actuator/metrics` and Prometheus registry export (`/actuator/prometheus`).

### Cardinality Protection Rule
To avoid memory exhaustion and slow Prometheus queries (time-series explosion), metrics tags are strictly bounded:
* **Allowed tags:** Static enumerations, HTTP methods (`GET`, `POST`), normalized route templates (`/api/jobs/{id}`), response status classes (`2xx`, `4xx`, `5xx`), failure categories, and caller service names.
* **Prohibited tags:** User IDs, candidate IDs, company IDs, email addresses, order IDs, un-normalized raw request paths, or random UUIDs.

---

## 2. Complete Metrics Catalog

### 1. HTTP Request Metrics (`HttpRequestObservabilityMetrics`)

| Metric Name | Type | Description | Tags |
|---|---|---|---|
| `hyrrapp.http.requests.total` | Counter | Total count of handled HTTP requests | `uri` (normalized), `method`, `status_class`, `outcome` |
| `hyrrapp.http.requests.duration` | Timer | Latency distribution of HTTP requests | `uri` (normalized), `method`, `status_class` |

### 2. Internal Communication Metrics (`InternalCommunicationMetrics`)

| Metric Name | Type | Description | Tags |
|---|---|---|---|
| `hyrrapp.internal.requests.total` | Counter | Total internal inter-service REST calls | `caller`, `target_service`, `status_class`, `outcome` |
| `hyrrapp.internal.requests.duration` | Timer | Latency distribution of internal REST calls | `caller`, `target_service`, `status_class` |
| `hyrrapp.internal.requests.timeouts` | Counter | Internal HTTP calls that timed out | `caller`, `target_service` |
| `hyrrapp.internal.requests.failures` | Counter | Internal HTTP calls failing with I/O or connection error | `caller`, `target_service`, `failure_type` |
| `hyrrapp.internal.requests.retries` | Counter | Retry attempts executed for internal calls | `caller`, `target_service` |

### 3. Transactional Outbox Metrics (`OutboxObservabilityMetrics`)

| Metric Name | Type | Description | Tags |
|---|---|---|---|
| `hyrrapp.outbox.backlog` | Gauge | Instantaneous count of pending unpublished outbox events | *(None - Global per service)* |
| `hyrrapp.outbox.oldest_event_age_seconds` | Gauge | Age in seconds of the oldest unpublished pending event | *(None - Global per service)* |
| `hyrrapp.outbox.dispatched.total` | Counter | Total outbox events successfully dispatched | `event_type`, `outcome` |
| `hyrrapp.outbox.retries.total` | Counter | Retry attempts executed during outbox dispatch | `event_type` |
| `hyrrapp.outbox.quarantine.total` | Counter | Events moved to dead-letter quarantine after exceeding max attempts | `event_type`, `reason` |

### 4. Database Connection Pool Metrics (HikariCP)

| Metric Name | Type | Description | Tags |
|---|---|---|---|
| `hikaricp.connections.active` | Gauge | Active connections currently in use by queries | `pool` (`HikariPool-1`) |
| `hikaricp.connections.idle` | Gauge | Idle connections ready in the pool | `pool` (`HikariPool-1`) |
| `hikaricp.connections.pending` | Gauge | Threads waiting to acquire a connection | `pool` (`HikariPool-1`) |
| `hikaricp.connections.timeout.total` | Counter | Cumulative connection acquisition timeouts | `pool` (`HikariPool-1`) |
| `hikaricp.connections.creation` | Timer | Connection creation latency distribution | `pool` (`HikariPool-1`) |

### 5. JVM & System Runtime Metrics (Spring Boot Standard)

| Metric Name | Type | Description |
|---|---|---|
| `jvm.memory.used` | Gauge | Memory used by JVM heap and non-heap areas (`area=heap`, `area=nonheap`) |
| `jvm.gc.pause` | Timer | Duration and frequency of Garbage Collection pauses |
| `jvm.threads.live` | Gauge | Current count of live threads in the JVM |
| `process.uptime` | Gauge | The uptime of the Java virtual machine in seconds |
| `process.cpu.usage` | Gauge | Recent CPU utilization for the Java virtual machine process |

---

## 3. Route Template Normalization

Dynamic path parameters are mapped to low-cardinality static templates via `UriTemplateNormalizer`:

```
/api/companies/42/members/105           -> /api/companies/{id}/members/{id}
/api/applications/550e8400-e29b-41d4... -> /api/applications/{uuid}
/internal/billing/entitlements/999      -> /internal/billing/entitlements/{id}
```

This prevents the creation of millions of distinct metric tag permutations from unique database identifiers.
