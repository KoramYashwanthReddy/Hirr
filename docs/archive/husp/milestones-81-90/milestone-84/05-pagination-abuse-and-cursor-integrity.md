# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 05 — Pagination Abuse Defense and Cursor-Based Search Integrity

---

### 1. The Deep Pagination Problem in Distributed Search

In distributed search engines like OpenSearch, executing deep offset pagination (`from + size`) is inherently inefficient and vulnerable to denial-of-service abuse:

* To retrieve records from offset 10,000 with size 50 (`from=10000, size=50`), each of the N shards in the cluster must construct a priority queue containing 10,050 documents, sort them in memory, and serialize them to the coordinating node.
* The coordinating node must merge `N * 10,050` documents into memory, sort them, take the top 50, and discard the rest.
* If an attacker scripts concurrent requests with `from=50000`, `from=100000`, cluster JVM heap is instantly exhausted, leading to catastrophic garbage collection pauses and node dropouts.

---

### 2. Maximum Pagination Window Enforcement

HUSP enforces a strict upper bound on offset-based pagination:
* **Default Window Limit (`max_result_window`)**: `10,000` total documents (`from + size <= 10,000`).
* **Enforcement Action**: Any search request violating this ceiling is immediately rejected at the protection filter with `HTTP 400 Bad Request` or `HTTP 422 Unprocessable Entity`:
  ```json
  {
    "status": "BAD_REQUEST",
    "error": "PAGINATION_WINDOW_EXCEEDED",
    "message": "Offset pagination limit (10,000) exceeded. Current from (12,500) + size (50) = 12,550. Use cursor-based search_after for deep collection traversal.",
    "documentation_url": "/docs/husp/module-84/05-pagination-abuse-and-cursor-integrity.md"
  }
  ```

---

### 3. Cursor-Based Pagination (`search_after`) Architecture

For legitimate deep export or administrative review workflows, HUSP mandates **stateless cursor-based pagination** using OpenSearch `search_after` with tie-breaker sorting:

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as HUSP Search API
    participant OpenSearch as OpenSearch Cluster

    Note over Client,API: Initial Search Request
    Client->>API: POST /api/v1/search/candidates { "query": "react", "size": 50 }
    API->>OpenSearch: Query with sort: [_score: desc, id: asc], size: 50
    OpenSearch-->>API: 50 hits, lastSortValues: [3.824, "cand_91823"]
    API-->>Client: Results + next_cursor: "WzMuODI0LCAiY2FuZF85MTgyMyJd"

    Note over Client,API: Subsequent Cursor Traversal (O(1) memory per shard)
    Client->>API: POST /api/v1/search/candidates { "cursor": "WzMuODI0LCAiY2FuZF85MTgyMyJd", "size": 50 }
    API->>API: Decrypt & Validate Cursor Signature
    API->>OpenSearch: Query with search_after: [3.824, "cand_91823"], size: 50
    OpenSearch-->>API: Next 50 hits, updated sort values
    API-->>Client: Results + updated next_cursor
```

---

### 4. Cursor Integrity and Tamper Protection

To prevent attackers from crafting arbitrary cursor values to probe unindexed document partitions or bypass security checks:
1. **HMAC Signature Verification**:
   - The cursor payload `[sort_value, entity_id, query_hash, tenant_id, timestamp]` is serialized and signed using a cluster secret key (`HMAC-SHA256`).
   - Any modification to the cursor payload invalidates the signature, causing an immediate rejection.
2. **Tenant Affinity Enforcement**:
   - The cursor payload binds strictly to the caller's `tenant_id`. A cursor issued to Tenant A cannot be replayed by Tenant B.
3. **Time-To-Live (TTL) Expiration**:
   - Cursors have a maximum operational lifespan (e.g. 15 minutes). Expired cursors require restarting from page 1, preventing long-running dormant harvest scripts.

