# Hirr Unified Search Platform (HUSP) — Module 02: Data Flow Diagrams

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_DATA_FLOW_DIAGRAMS.md`

---

## 2. Authoritative Data Flow Specifications

This document defines the six fundamental data and request flows governing the Hirr Unified Search Platform. Each flow is represented via a standard Mermaid diagram and accompanied by an explicit architectural narrative.

---

### Flow 1: User Search Request Flow

```mermaid
sequenceDiagram
    autonumber
    actor User as User / Browser
    participant GW as hyrrapp-gateway (8080)
    participant Auth as SecurityContext / JWT
    participant SC as GlobalSearchController (8088)
    participant Cache as Redis 7 Cache
    participant Engine as OpenSearch 2.x
    
    User->>GW: GET /api/v1/search/jobs?q=Java&mode=REMOTE
    Note over GW: 1. Inject W3C traceparent<br/>2. Strip untrusted client tenant headers<br/>3. Check Rate Limit (100 RPM)
    GW->>SC: Proxy request with Authorization: Bearer <JWT>
    SC->>Auth: Extract authenticated principal & verified companyId
    Auth-->>SC: Principal: Recruiter (Company: 42, Roles: [ROLE_RECRUITER])
    SC->>Cache: Lookup key "husp:cache:42:jobs:hash(params)"
    alt Cache Hit (<10ms)
        Cache-->>SC: Return cached JSON payload
        SC-->>GW: HTTP 200 OK (X-Cache: HIT)
        GW-->>User: Render search results
    else Cache Miss (<50ms)
        Cache-->>SC: Cache Null
        Note over SC: Build OpenSearch Query DSL:<br/>- Multi-match text query<br/>- Injected Filter: status = 'ACTIVE'<br/>- Injected Filter: company_id = 42 (if private)
        SC->>Engine: POST /husp_jobs_active/_search
        Engine-->>SC: Raw Hits & Aggregation Buckets
        Note over SC: Map to DTOs & Store in Redis (TTL: 120s)
        SC->>Cache: SETEX "husp:cache:42:jobs:hash(params)" 120 payload
        SC-->>GW: HTTP 200 OK (X-Cache: MISS)
        GW-->>User: Render search results
    end
```

#### Narrative:
1. The user initiates a search from the frontend. The request enters `hyrrapp-gateway` on Port 8080.
2. The Gateway inspects rate limits, strips any spoofed `X-Tenant-ID` headers, injects W3C correlation headers (`traceparent`), and proxies the call to `hyrrapp-search-service` on Port 8088.
3. The Search Service validates the cryptographic JWT token, extracting the caller's identity and authoritative company ID from server-side claims.
4. The service constructs a deterministic cache key namespaced by tenant ID and query parameters.
5. If a valid cache entry exists in Redis, it is returned immediately with `X-Cache: HIT`.
6. On a cache miss, the query builder constructs an OpenSearch DSL query, appending non-removable server-side tenant and status filters (`status = 'ACTIVE'`).
7. OpenSearch executes the query, scoring hits via BM25 and computing facet aggregation tallies in a single roundtrip.
8. Results are serialized into DTOs, stored in Redis with a 120s TTL, and returned to the client.

---

### Flow 2: Domain Data Change Ingestion Flow

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter as Recruiter / System
    participant Core as Authoritative Service (Monolith)
    participant PG as PostgreSQL 16
    participant Relay as Outbox Publisher Daemon
    participant Kafka as Apache Kafka (Port 9094)
    participant Worker as Search Event Consumer (8088)
    participant Engine as OpenSearch 2.x
    
    Recruiter->>Core: Publish Job Posting (POST /api/v1/jobs)
    activate Core
    Note over Core: Begin Transaction
    Core->>PG: INSERT INTO job_postings (...)
    Core->>PG: INSERT INTO search_outbox_events (id, event_type, payload, status)
    Note over Core: Commit Transaction (Atomicity Guaranteed)
    deactivate Core
    Core-->>Recruiter: HTTP 201 Created (Job Published)
    
    loop Scheduled Outbox Polling / CDC Relay
        Relay->>PG: SELECT * FROM search_outbox_events WHERE status = 'PENDING'
        Relay->>Kafka: Publish to 'search-job-events'
        Relay->>PG: UPDATE search_outbox_events SET status = 'PUBLISHED'
    end
    
    Kafka->>Worker: Consume JobPostingPublishedEvent
    activate Worker
    Note over Worker: Idempotency Check via search_inbox_events
    Worker->>PG: INSERT INTO search_inbox_events (id, status)
    alt Event Already Processed
        Worker-->>Kafka: Acknowledge & Skip (No duplicate work)
    else New Event
        Note over Worker: Transform to JobSearchDocument:<br/>- Tokenize title & skills<br/>- Clean description HTML<br/>- Add facet tags
        Worker->>Engine: PUT /husp_jobs_active/_doc/{job_id}
        Engine-->>Worker: HTTP 200 OK (Indexed)
        Worker->>PG: UPDATE search_inbox_events SET status = 'PROCESSED'
        Worker-->>Kafka: Commit Offset
    end
    deactivate Worker
```

#### Narrative:
1. A recruiter publishes a job posting. The authoritative service writes the job record to `job_postings` and writes an event to `search_outbox_events` in the **same atomic database transaction**.
2. The transaction commits. The HTTP response returns to the recruiter with zero delay from search indexing.
3. An asynchronous outbox relay daemon reads pending outbox events and publishes them to the Kafka topic `search-job-events`.
4. The search indexing consumer in `hyrrapp-search-service` receives the event.
5. The consumer verifies the event ID against `search_inbox_events`. Duplicate deliveries are immediately skipped without reindexing overhead.
6. The consumer transforms the entity payload into a read-model `JobSearchDocument` and indexes it in OpenSearch via REST API within the <= 2.0s consistency SLA.

---

### Flow 3: Initial Indexing & Bulk Reconciliation Flow

```mermaid
sequenceDiagram
    autonumber
    actor Admin as System Admin / Scheduled Cron
    participant Reindex as Bulk Reindex Worker (8088)
    participant PG as PostgreSQL 16 (Authoritative)
    participant Engine as OpenSearch 2.x
    
    Admin->>Reindex: Trigger Reindex (POST /internal/v1/search/reindex?domain=JOBS)
    Note over Reindex: 1. Generate new target index: husp_jobs_v2<br/>2. Apply mapping template & analyzers
    Reindex->>Engine: PUT /husp_jobs_v2 (Create Index)
    
    loop Paginated Stream (1,000 records / batch)
        Reindex->>PG: SELECT * FROM job_postings WHERE status = 'ACTIVE' LIMIT 1000 OFFSET :x
        PG-->>Reindex: 1,000 Job Records
        Note over Reindex: Transform batch to OpenSearch Bulk Request
        Reindex->>Engine: POST /husp_jobs_v2/_bulk
        Engine-->>Reindex: 1,000 Documents Created
    end
    
    Note over Reindex: Reconciliation Check:<br/>Compare PostgreSQL count with OpenSearch count
    Reindex->>Engine: GET /husp_jobs_v2/_count
    Engine-->>Reindex: Doc Count Verified
    
    Note over Reindex: Atomic Zero-Downtime Alias Swap
    Reindex->>Engine: POST /_aliases (Remove 'husp_jobs_active' from v1, Add to v2)
    Engine-->>Reindex: Alias Swapped Atomically
    Reindex->>Engine: DELETE /husp_jobs_v1 (Prune Old Index)
    Reindex-->>Admin: Reindexing Complete (Zero Downtime)
```

#### Narrative:
1. Reindexing begins by creating a new versioned index (`husp_jobs_v2`) with the latest mappings and analyzers.
2. The reindexer streams active records from PostgreSQL in memory-bounded batches (1,000 records).
3. Batches are ingested into `husp_jobs_v2` using OpenSearch Bulk API.
4. Total document counts are validated against source database records.
5. Once verified, an atomic alias swap shifts the pointer `husp_jobs_active` from `v1` to `v2`. Search traffic switches instantly with zero downtime. Old indexes are pruned.

---

### Flow 4: Search Failure & Graceful Degradation Flow

```mermaid
sequenceDiagram
    autonumber
    actor User as User / Browser
    participant SC as GlobalSearchController (8088)
    participant CB as Circuit Breaker (Resilience4j)
    participant OS as OpenSearch 2.x Cluster
    participant Local as LocalProjectionSearchEngine
    participant ProjDB as Local Search Projections DB
    participant Metric as Telemetry Registry
    
    User->>SC: GET /api/v1/search/jobs?q=Frontend
    SC->>CB: Execute query via Circuit Breaker
    alt Normal Cluster State
        CB->>OS: POST /husp_jobs_active/_search
        OS-->>CB: Search Hits
        CB-->>SC: Normal Search Response
        SC-->>User: Search Results
    else OpenSearch Outage / Network Timeout (>3000ms)
        CB->>OS: Connection Failed / Socket Timeout
        Note over CB: Trip Circuit Breaker (State: OPEN)<br/>Invoke Fallback Handler
        Metric->>Metric: Increment search.engine.failures counter
        CB->>Local: Execute fallback query(criteria)
        Local->>ProjDB: SELECT * FROM search_job_projections WHERE ...
        ProjDB-->>Local: Projection Rows
        Note over Local: Apply token relevance & return cached facets
        Local-->>SC: Degraded Search Response (fallback: true)
        SC-->>User: HTTP 200 OK (With Warning Header: X-Search-Degraded: true)
    end
```

#### Narrative:
1. User queries are routed through a circuit breaker protecting OpenSearch calls.
2. In normal operation, queries execute against OpenSearch in <50ms.
3. If OpenSearch suffers a transient outage, connection drop, or socket timeout (>3,000ms), the circuit breaker opens.
4. A metric `search.engine.failures` is immediately recorded.
5. Instead of returning a fatal HTTP 500 error, execution falls back automatically to `LocalProjectionSearchEngine`.
6. The local engine queries localized projection tables in the relational database, applying token matching.
7. The user receives valid search results accompanied by a response header (`X-Search-Degraded: true`), maintaining 100% search uptime during cluster outages.

---

### Flow 5: Authorization & Tenant Isolation Flow

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter as Recruiter (Company: 99, Role: RECRUITER)
    actor Candidate as Candidate (User: 501, Role: USER)
    participant GW as hyrrapp-gateway (8080)
    participant SC as GlobalSearchController (8088)
    participant Auth as SearchSecurityEnforcer
    participant Engine as OpenSearch 2.x
    
    rect rgb(240, 248, 255)
        Note over Candidate,Engine: Scenario A: Candidate attempts talent search
        Candidate->>GW: GET /api/v1/search/candidates?skill=Java
        GW->>SC: Proxy with Candidate JWT (Role: ROLE_USER)
        SC->>Auth: Verify Talent Search Permission
        Auth-->>SC: Access Denied! (Only RECRUITER / ADMIN allowed)
        SC-->>GW: HTTP 403 Forbidden (TALENT_SEARCH_RESTRICTED)
        GW-->>Candidate: Error: Recruiter authorization required
    end
    
    rect rgb(245, 255, 245)
        Note over Recruiter,Engine: Scenario B: Authorized recruiter searches pipeline
        Recruiter->>GW: GET /api/v1/search/candidates?skill=Java
        GW->>SC: Proxy with Recruiter JWT (Company: 99, Role: ROLE_RECRUITER)
        SC->>Auth: Verify Talent Search Permission
        Auth-->>SC: Authorized (Company: 99)
        Note over SC: Enforce Invariants:<br/>1. Search only 'husp_candidates_v1'<br/>2. Filter: searchable = TRUE<br/>3. Exclude all PII fields (email, phone, address)
        SC->>Engine: POST /husp_candidates_v1/_search (PII-Excluded Projection)
        Engine-->>SC: Sourced Talent Cards (Public Badges Only)
        SC-->>GW: HTTP 200 OK
        GW-->>Recruiter: Display talent cards
    end
```

#### Narrative:
1. When a general user/candidate attempts to query talent discovery (`/api/v1/search/candidates`), the `SearchSecurityEnforcer` inspects the caller's granted authorities.
2. Because the caller lacks `ROLE_RECRUITER` or `ROLE_COMPANY_ADMIN`, the request **fails closed** immediately with HTTP 403 Forbidden. OpenSearch is never queried.
3. When an authorized recruiter from Company 99 queries talent, authorization succeeds.
4. The query enforcer injects mandatory privacy filters (`searchable = true`) and restricts fields strictly to professional badges.
5. Sensitive candidate PII (phone, email, residential address, resume paths) is completely absent from the index and responses.

---

### Flow 6: Cache Interaction Flow

```mermaid
sequenceDiagram
    autonumber
    actor User as User / Browser
    participant SC as GlobalSearchController (8088)
    participant Redis as Redis 7 Cache
    participant Engine as OpenSearch 2.x
    
    User->>SC: GET /api/v1/search/jobs?q=Architect
    Note over SC: Compute deterministic cache key:<br/>"husp:cache:public:jobs:" + SHA256("q=Architect")
    SC->>Redis: GET "husp:cache:public:jobs:hash"
    alt Cache Hit
        Redis-->>SC: Serialized Cached SearchResponse
        SC-->>User: HTTP 200 OK (X-Cache: HIT)
    else Cache Miss (Stampede Mutex Protection)
        Redis-->>SC: Cache Null
        Note over SC: Acquire Redis Mutex Lock (TTL: 5s):<br/>SETNX "husp:lock:public:jobs:hash" 1
        alt Lock Acquired
            SC->>Engine: Execute OpenSearch Query
            Engine-->>SC: Raw Search Hits & Facets
            SC->>Redis: SETEX "husp:cache:public:jobs:hash" 120 responseJson
            SC->>Redis: DEL "husp:lock:public:jobs:hash"
            SC-->>User: HTTP 200 OK (X-Cache: MISS)
        else Lock Contested (Concurrent Requests)
            Note over SC: Wait 50ms and retry Redis lookup
            SC->>Redis: GET "husp:cache:public:jobs:hash"
            Redis-->>SC: Cached SearchResponse (Populated by winning thread)
            SC-->>User: HTTP 200 OK (X-Cache: HIT_MUTEX)
        end
    end
```

#### Narrative:
1. Search queries are intercepted by the cache boundary before querying OpenSearch.
2. The cache key is computed deterministically incorporating tenant scoping and parameter hashes.
3. On a cache hit, the response returns in <10ms without touching OpenSearch.
4. On a cache miss under high concurrency, a distributed mutex lock (`SETNX` with 5s expiry) is acquired by the first thread.
5. The winning thread queries OpenSearch, populates Redis, and releases the lock.
6. Concurrent threads wait 50ms and read the freshly cached result, completely preventing cache stampedes and thundering herd load spikes on the OpenSearch cluster.

