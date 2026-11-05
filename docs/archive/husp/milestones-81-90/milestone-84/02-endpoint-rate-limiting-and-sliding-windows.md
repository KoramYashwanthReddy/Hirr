# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 02 — Endpoint Rate Limiting and Sliding-Window Token Buckets

---

### 1. Overview & Objective

HUSP endpoints exhibit significantly different resource consumption, data sensitivity, and operational cost characteristics. For example, generating real-time query suggestions consumes minimal CPU and memory, whereas executing a candidate search across millions of profiles with hybrid vector ranking and contextual snippet highlighting demands significant OpenSearch and database throughput. Furthermore, bulk candidate export endpoints pose severe data exfiltration risks.

Therefore, Module 84 establishes **endpoint-specific granular rate limits** coupled with **sliding-window token buckets** to protect each category of search traffic appropriately.

---

### 2. Endpoint Categories & Default Limits

| Endpoint Category | URL Pattern / Route Target | Default Limit | Burst Capacity | Window Duration | Primary Abuse Risk Addressed |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Candidate Search** | `/api/v1/search/candidates`, `/api/search/candidates` | **60 req/min** | 15 req | 60 seconds | PII scraping, candidate pool harvesting, Lucene CPU spikes |
| **Search Suggestions** | `/api/v1/search/suggestions`, `/api/search/suggestions` | **120 req/min** | 30 req | 60 seconds | Dictionary scanning, prefix brute-forcing, credential stuffing |
| **Bulk Exports** | `/api/v1/search/export`, `/api/search/export` | **10 req/min** | 2 req | 60 seconds | Mass data exfiltration, database connection exhaustion |
| **General / Facets / Highlighting** | `/api/v1/search/**`, `/api/search/**` | **180 req/min** | 40 req | 60 seconds | General DoS, distributed brute-force attacks |

---

### 3. Sliding-Window Algorithm & State Tracking

Rather than primitive fixed-window counters that suffer from the "double-burst" vulnerability at window boundaries (where an attacker sends `2x` the limit across the boundary second), HUSP implements a **sliding-window log and token-bucket hybrid model**:

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant Filter as SearchAbuseProtectionFilter
    participant Service as SearchAbuseProtectionService
    participant Redis as Redis Cluster (Sorted Sets)
    participant Core as Search Engine Core

    Client->>Filter: GET /api/v1/search/candidates?q=java
    Filter->>Service: evaluateRateLimit(actorId, clientIp, "search_candidates")
    Service->>Redis: ZREMRANGEBYSCORE key 0 (now - 60000ms)
    Service->>Redis: ZCARD key
    Redis-->>Service: currentCount = 42 (limit = 60)
    
    alt Under Limit
        Service->>Redis: ZADD key now (now + randomNonce)
        Service->>Redis: EXPIRE key 60s
        Service-->>Filter: RateLimitResult(allowed=true, remaining=17, resetSeconds=42)
        Filter->>Core: Forward search request
        Core-->>Filter: SearchResponse
        Filter->>Filter: Add X-RateLimit-Limit: 60, X-RateLimit-Remaining: 17
        Filter-->>Client: 200 OK
    else Limit Exceeded
        Service-->>Filter: RateLimitResult(allowed=false, remaining=0, resetSeconds=35)
        Filter->>Service: recordIncident(EXCESSIVE_REQUEST_BURST, HIGH_RISK, THROTTLE)
        Filter->>Filter: Add Retry-After: 35
        Filter-->>Client: 429 Too Many Requests (Rate limit exceeded)
    end
```

---

### 4. HTTP Headers Specification

All HUSP search responses include standardized RFC-compliant rate limit and protection telemetry headers:

1. `X-RateLimit-Limit`: Maximum allowable requests within the current 60-second window.
2. `X-RateLimit-Remaining`: Count of remaining permitted requests before throttling occurs.
3. `X-RateLimit-Reset`: Milliseconds remaining until the current sliding window expires.
4. `X-Search-Protection`: Diagnostic indicator indicating protection status (`ACTIVE; status=EVALUATED; mode=ENFORCING`).
5. `Retry-After`: Included on all `HTTP 429 Too Many Requests` responses, specifying seconds the client must wait.

---

### 5. Multi-Tier Actor Identification Strategy

Rate limits are evaluated against a hierarchical composite key:
1. **Authenticated User + Tenant**: `actor:{tenant_id}:{user_id}:{endpoint}` — prevents rogue credentials from affecting other users within the same tenant or other tenants.
2. **Client IP Address**: `ip:{client_ip}:{endpoint}` — prevents unauthenticated bots, spoofed user IDs, or rotating anonymous sessions from overwhelming the system.
3. **Session / Client Fingerprint**: Used for tracking headless browser patterns across IP rotations.

