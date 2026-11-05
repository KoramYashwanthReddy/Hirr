# HUSP Module 52 — Business Continuity Plan (BCP)

## 1. Purpose & Scope

The HUSP Business Continuity Plan (BCP) defines the operating procedures, automated failovers, and communication protocols to maintain vital recruitment search operations during catastrophic outages affecting the primary search cluster.

The core objective is to prevent complete application paralysis when OpenSearch experiences unrecoverable failures, multi-hour outages, or extended data reconstruction windows.

---

## 2. Degraded Business Continuity Search Engine

HUSP incorporates a built-in fallback search implementation: `LocalProjectionSearchEngine`.

### Architecture of Degraded Mode
```
                      +-----------------------------+
                      | Incoming Search Request     |
                      +-----------------------------+
                                     |
                                     v
                   +-----------------------------------+
                   | Is Degraded Continuity Mode Active?|
                   +-----------------------------------+
                             /               \
                    YES    /                   \  NO
                         /                       \
                        v                         v
       +-------------------------------+   +-----------------------------+
       | LocalProjectionSearchEngine   |   | OpenSearch Cluster Engine   |
       | - Direct SQL / JPA Projections|   | - Distributed Vector Search |
       | - Relational Text Matching    |   | - High-performance BM25    |
       | - Exact Candidate/Job Filters |   | - Multi-facet aggregations  |
       | - Zero OpenSearch Dependency  |   | - High concurrency scaling  |
       +-------------------------------+   +-----------------------------+
```

### Supported Functionality in Degraded Mode:
- Candidate search by name, email, job title, and stage.
- Job search by title, department, location, and status (`OPEN`, `CLOSED`).
- Multi-tenant boundary filtering (strictly enforced in SQL `WHERE tenant_id = ?`).
- Pagination (limit/offset).

### Disabled / Degraded Features in Degraded Mode:
- Dense semantic vector embeddings (OpenSearch neural search).
- Complex nested aggregations and real-time facet bucket counts.
- Fuzzy typographical spell correction.
- Ultra-high throughput search (> 1,000 QPS throttled to protect database).

---

## 3. Disaster Declaration & Continuity Activation

### Trigger Conditions for Activating Degraded Continuity Mode:
1. OpenSearch cluster status remains `RED` for more than 5 consecutive minutes.
2. Search query error rate exceeds 50% across 3 consecutive Prometheus scraping windows.
3. OpenSearch infrastructure provider declares a catastrophic data center or regional outage.
4. Active disaster recovery index reconstruction is underway following index loss.

### Operational Activation:
```http
POST /api/v1/search/admin/recovery/degraded-mode?active=true
Authorization: Bearer <SUPERADMIN_JWT>
```
The service atomically toggles `degradedModeActive = true`. All search controllers immediately switch to `LocalProjectionSearchEngine` without requiring application server restarts.

### Operational Deactivation (Return to Normal Operations):
Once index reconstruction passes the consistency gate and alias cutover succeeds:
```http
POST /api/v1/search/admin/recovery/degraded-mode?active=false
Authorization: Bearer <SUPERADMIN_JWT>
```
Queries seamlessly return to OpenSearch indices.

