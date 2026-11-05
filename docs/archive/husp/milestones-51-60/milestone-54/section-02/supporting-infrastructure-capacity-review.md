# HUSP Module 54 — Supporting Infrastructure Capacity Review

## 1. PostgreSQL Capacity & Connection Pool Dynamics

PostgreSQL serves as the sole authoritative repository for candidates, jobs, companies, and tombstones.

### Connection Pool Configuration:
- **Client Pooler**: HikariCP embedded in each `hyrrapp-search-service` instance.
- **Per-Pod Pool Size**:
  - `maximum-pool-size: 10`
  - `minimum-idle: 5`
  - `connection-timeout: 30000ms`
- **PostgreSQL Server Capacity**:
  - Default `max_connections: 100`.
  - Allocated across services:
    - `hyrrapp-search-service` (10 connections/pod)
    - `hyrrapp-jobs-service` (10 connections/pod)
    - `hyrrapp-profile-service` (10 connections/pod)
    - Administrative and replication headroom (20 connections)
- **Scaling Limit**:
  Without an external connection pooler (PgBouncer), `hyrrapp-search-service` cannot scale beyond **3–4 instances** in a shared database deployment without risk of connection exhaustion.

---

## 2. Redis Caching Capacity & Memory Budget

Redis provides the distributed L2 cache layer for query results, facet aggregations, and query suggestions.

### Memory Sizing Model:
- **Average Cached Result Size**: ~ 15 KB (Compressed JSON envelope of 20 blended hits).
- **Working Set Volume**: 10,000 active unique recruiter queries per day.
- **RAM Required**:
  $$\text{Memory} = 10,000 \times 15\text{ KB} \approx 150\text{ MB}$$
- **TTL Policies**:
  - Query results: 300 seconds (5 minutes).
  - Facet counts: 3600 seconds (1 hour).
  - Autocomplete prefixes: 60 seconds.
- **Eviction Strategy**: `volatile-lru` (Evicts least recently used keys with an explicit TTL when memory limit is reached).

---

## 3. Kafka Capacity & Partition Sizing

Kafka provides durable asynchronous event transmission from domain services to `SearchIngestionWorker`.

### Partition Sizing vs. Horizontal Consumer Scale:
- In Kafka, **maximum consumer parallelism in a single consumer group equals the partition count of the topic**.

| Topic | Current Partitions | Max Parallel Consumers | Scaling Trigger |
| :--- | :---: | :---: | :--- |
| `husp.events.jobs.v1` | 3 | 3 pods | If consumer lag exceeds 5,000 records for > 5 mins |
| `husp.events.candidates.v1` | 3 | 3 pods | If candidate update lag exceeds 5,000 records |
| `husp.events.companies.v1` | 2 | 2 pods | Low volume domain; 2 partitions adequate |
| `husp.events.content.v1` | 2 | 2 pods | Low volume domain; 2 partitions adequate |

**Recommendation**: When horizontal scaling exceeds 3 application pods, increase partition counts on `jobs` and `candidates` from 3 to 6 partitions via Kafka administrative tools.

