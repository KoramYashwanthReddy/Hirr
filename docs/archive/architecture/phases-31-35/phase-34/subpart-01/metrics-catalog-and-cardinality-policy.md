# HirrApp Module 34 — Metrics Catalog and Low-Cardinality Policy

## 1. Cardinality Policy & Prevention of Metric Series Explosion

In time-series databases such as Prometheus, VictoriaMetrics, and Datadog, metric memory footprint is a product of label key-value permutations. High-cardinality tags (such as raw numeric IDs, email addresses, or query strings) cause exponential index explosion, high scraping latency, and out-of-memory crashes.

### Cardinality Invariant Rules
1. **No User/Entity IDs in Tag Values**: Never attach `userId`, `candidateId`, `jobId`, `companyId`, or `applicationId` as tags.
2. **Strict URI Normalization**: All HTTP paths are mapped to static parameterized templates (`UriTemplateNormalizer`).
3. **Bounded Dimensions Only**: Tags are restricted to low-cardinality sets:
   - `method`: `GET`, `POST`, `PUT`, `DELETE`, `PATCH`
   - `uri`: Static template (e.g. `/api/v1/jobs/{id}`)
   - `status_class`: `2xx`, `3xx`, `4xx`, `5xx`, `error`
   - `outcome`: `SUCCESS`, `CLIENT_ERROR`, `SERVER_ERROR`, `UNKNOWN`

---

## 2. Core Metrics Catalog

### 2.1 HTTP & API Gateway Metrics
| Metric Name | Type | Description | Tags / Dimensions |
| :--- | :--- | :--- | :--- |
| `hyrrapp.http.requests.total` | Counter | Total volume of HTTP requests processed | `method`, `uri`, `status_class`, `outcome` |
| `hyrrapp.http.requests.duration` | Timer | Request latency distribution in seconds | `method`, `uri`, `status_class`, `outcome` |
| `hyrrapp.http.errors.total` | Counter | Count of failed requests (4xx and 5xx) | `method`, `uri`, `status_class`, `outcome` |

### 2.2 Database Connection Pool (HikariCP)
| Metric Name | Type | Description | Dimensions |
| :--- | :--- | :--- | :--- |
| `hyrrapp.db.pool.active` | Gauge | Currently active in-use connections | `pool="HikariPool-1"` |
| `hyrrapp.db.pool.idle` | Gauge | Idle available database connections | `pool="HikariPool-1"` |
| `hyrrapp.db.pool.threads_awaiting` | Gauge | Threads blocked waiting for a connection | `pool="HikariPool-1"` |
| `hyrrapp_db_pool_utilization_percent`| Gauge | Active connections divided by pool size (%) | `pool="HikariPool-1"` |

### 2.3 Distributed Cache & Rate Limiting (Redis)
| Metric Name | Type | Description | Dimensions |
| :--- | :--- | :--- | :--- |
| `hyrrapp.redis.operations.total` | Counter | Total Redis cache read/write operations | `operation`, `status` |
| `hyrrapp.redis.connection.failures`| Counter | Number of failed Redis connection attempts | `error_type` |
| `hirr_billing_redis_fallback_active` | Gauge | Flag (1 or 0) indicating fallback mode active | `region` |

### 2.4 JVM Runtime Metrics
| Metric Name | Type | Description | Dimensions |
| :--- | :--- | :--- | :--- |
| `jvm.memory.used` | Gauge | Used JVM memory in bytes | `area="heap\|nonheap"`, `id` |
| `jvm.memory.max` | Gauge | Max configurable JVM memory in bytes | `area="heap\|nonheap"`, `id` |
| `jvm.threads.live` | Gauge | Current live thread count | None |
| `jvm.gc.pause` | Timer | Time spent paused in garbage collection | `action`, `cause` |

### 2.5 Transactional Outbox & Event Pipeline
| Metric Name | Type | Description | Dimensions |
| :--- | :--- | :--- | :--- |
| `hyrrapp_outbox_events_lag` | Gauge | Number of unpublished events in outbox | `topic` |
| `hyrrapp.outbox.events.published.total`| Counter| Successfully dispatched outbox events | `topic`, `status` |

