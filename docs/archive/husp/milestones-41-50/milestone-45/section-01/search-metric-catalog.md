# Module 45 — Search Metric Catalog

## 1. Overview

This catalog documents all operational metrics registered and emitted by the Hirr Unified Search Platform (HUSP). Every metric adheres strictly to low-cardinality governance rules and conforms to Spring Boot Actuator and Prometheus conventions.

## 2. Standard Metric Definitions

### 2.1 Request and Latency Metrics

#### `husp.search.requests`
- **Type**: Counter
- **Unit**: Requests
- **Description**: Total number of search requests executed across all search entry points.
- **Allowed Tags**:
  - `domain`: `job`, `company`, `candidate`, `document`, `facet`, `suggestion`, `popular`, `recent`, `unified`, `all`
  - `status`: `success`, `empty`, `validation_error`, `auth_error`, `error`
  - `auth_tier`: `public`, `candidate`, `user`, `recruiter`, `admin`, `internal`, `unknown`
- **Emission Point**: `GlobalSearchController` entry/exit interceptors.

#### `husp.search.duration`
- **Type**: Timer
- **Unit**: Seconds (nanosecond precision)
- **Description**: End-to-end execution latency for search requests from controller receipt to response dispatch.
- **Allowed Tags**:
  - `domain`: `job`, `company`, `candidate`, `document`, `facet`, `suggestion`, `popular`, `recent`, `unified`, `all`
  - `status`: `success`, `empty`, `error`
- **Emission Point**: `GlobalSearchController`.

#### `husp.search.results.count`
- **Type**: DistributionSummary
- **Unit**: Items
- **Description**: Distribution of matching records returned per successful or empty search request.
- **Allowed Tags**:
  - `domain`: `job`, `company`, `candidate`, `document`, `all`
- **Emission Point**: `GlobalSearchController` / `UnifiedSearchExecutionPort`.

---

### 2.2 Retrieval Engine Metrics

#### `husp.search.retrieval.requests`
- **Type**: Counter
- **Unit**: Requests
- **Description**: Number of queries executed against downstream retrieval engines.
- **Allowed Tags**:
  - `engine`: `opensearch`, `local_projection`
  - `domain`: `job`, `company`, `candidate`, `document`, `all`
  - `status`: `success`, `failed`
- **Emission Point**: `OpenSearchMultiFieldRetrievalEngine`.

#### `husp.search.retrieval.duration`
- **Type**: Timer
- **Unit**: Seconds
- **Description**: Latency of downstream retrieval execution at the engine boundary.
- **Allowed Tags**:
  - `engine`: `opensearch`, `local_projection`
  - `domain`: `job`, `company`, `candidate`, `document`, `all`
  - `status`: `success`, `failed`
- **Emission Point**: `OpenSearchMultiFieldRetrievalEngine`.

---

### 2.3 Multi-Tier Cache Metrics

#### `husp.search.cache.operations`
- **Type**: Counter
- **Unit**: Operations
- **Description**: Count of cache operations broken down by tier, operation, and outcome.
- **Allowed Tags**:
  - `tier`: `l1`, `l2`, `both`
  - `op`: `get`, `put`, `evict`, `fallback`
  - `outcome`: `hit`, `miss`, `fallback`, `error`, `evicted`, `success`
- **Emission Point**: `DualTierSearchCacheManager`.

#### `husp.search.cache.duration`
- **Type**: Timer
- **Unit**: Seconds
- **Description**: Latency of cache operations across memory and Redis distributed tiers.
- **Allowed Tags**:
  - `tier`: `l1`, `l2`
  - `op`: `get`, `put`
- **Emission Point**: `DualTierSearchCacheManager`.

---

### 2.4 Data Deletion and Privacy Metrics

#### `husp.search.deletion.operations`
- **Type**: Counter
- **Unit**: Operations
- **Description**: Count of authoritative entity deletions, GDPR user purges, tenant teardowns, and tombstone cleanups.
- **Allowed Tags**:
  - `op`: `delete_entity`, `purge_user`, `purge_tenant`, `prune_tombstones`
  - `status`: `success`, `failed`
- **Emission Point**: `DefaultSearchDataDeletionService`.

#### `husp.search.deletion.duration`
- **Type**: Timer
- **Unit**: Seconds
- **Description**: Execution time required to complete privacy erasure and index/cache invalidation.
- **Allowed Tags**:
  - `op`: `delete_entity`, `purge_user`, `purge_tenant`, `prune_tombstones`
  - `status`: `success`, `failed`
- **Emission Point**: `DefaultSearchDataDeletionService`.

---

### 2.5 Error Classification Metrics

#### `husp.search.errors`
- **Type**: Counter
- **Unit**: Errors
- **Description**: Categorized failure events across the search lifecycle without leaking error strings.
- **Allowed Tags**:
  - `category`: `invalid_request`, `authorization_denied`, `dependency_unavailable`, `timeout`, `indexing_error`, `event_processing_error`, `cache_error`, `cluster_error`, `connection_refused`, `unmapped`, `internal_error`
  - `domain`: `job`, `company`, `candidate`, `document`, `all`
- **Emission Point**: Controller, engine, and service error handlers.

