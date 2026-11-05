# Module 45 — Health Check and Dependency Visibility

## 1. Overview

Search platform resilience requires clear, unambiguous visibility into external dependency health (OpenSearch cluster, Redis distributed cache, PostgreSQL projection store, and Kafka event consumers) while ensuring that temporary degradation of secondary services does not crash the search service or cause false-positive cluster restarts.

## 2. Health Indicator Architecture

```mermaid
classDiagram
    class HealthIndicator {
        <<interface>>
        +health() Health
    }

    class SearchPlatformHealthIndicator {
        -OpenSearchHealthIndicator openSearchHealth
        -SearchCacheHealthIndicator cacheHealth
        -SearchIngestionHealthIndicator ingestionHealth
        -JobSearchProjectionRepository jobRepository
        +health() Health
    }

    class OpenSearchHealthIndicator {
        -OpenSearchProperties properties
        -ObjectProvider~OpenSearchClient~ clientProvider
        +health() Health
    }

    class SearchCacheHealthIndicator {
        -SearchCacheProperties properties
        -ObjectProvider~StringRedisTemplate~ redisTemplateProvider
        -ObjectProvider~SearchCacheService~ cacheServiceProvider
        +health() Health
    }

    class SearchIngestionHealthIndicator {
        -SearchIngestionConsumerProperties consumerProperties
        -SearchInboxEventRepository inboxEventRepository
        -SearchTombstoneRepository tombstoneRepository
        +health() Health
    }

    HealthIndicator <|.. SearchPlatformHealthIndicator
    HealthIndicator <|.. OpenSearchHealthIndicator
    HealthIndicator <|.. SearchCacheHealthIndicator
    HealthIndicator <|.. SearchIngestionHealthIndicator
    SearchPlatformHealthIndicator *-- OpenSearchHealthIndicator
    SearchPlatformHealthIndicator *-- SearchCacheHealthIndicator
    SearchPlatformHealthIndicator *-- SearchIngestionHealthIndicator
```

## 3. Indicator Specifications

### 3.1 `SearchPlatformHealthIndicator` (`searchPlatformHealthIndicator`)
Composite platform indicator combining retrieval, cache, ingestion, and projection store readiness.
- **Healthy Outcome**:
  ```json
  {
    "status": "UP",
    "details": {
      "searchCapability": "ACTIVE",
      "opensearchIntegration": "HEALTHY",
      "cacheTier": "CONNECTED",
      "ingestionPipeline": "ACTIVE",
      "activeJobProjections": 1250
    }
  }
  ```
- **Fallback Outcome**:
  If OpenSearch is disabled or unreachable, returns `searchCapability="ACTIVE"` and `opensearchIntegration="LOCAL_FALLBACK"`.

### 3.2 `OpenSearchHealthIndicator` (`opensearchHealthIndicator`)
Direct cluster health probe using OpenSearch client ping API.
- **Enabled & Healthy**:
  - Probes cluster via `client.ping()`.
  - Returns `UP` with `status="HEALTHY"`, `mode="REMOTE_CLUSTER"`.
- **Disabled**:
  - Returns `UP` with `status="LOCAL_FALLBACK"`, `mode="LOCAL_FALLBACK"`, `clusterEndpoint="SIMULATED"`.
- **Unreachable**:
  - Returns `UP` with `status="LOCAL_FALLBACK"`, `degradationReason="CLUSTER_UNREACHABLE"`. Never crashes the search application.

### 3.3 `SearchCacheHealthIndicator` (`searchCacheHealthIndicator`)
Multi-tier cache connectivity probe.
- **L2 Redis Available**:
  - Probes Redis connection via connection factory `ping()`.
  - On `"PONG"`, returns `status="CONNECTED"`, `tier="DUAL_TIER_L1_L2"`, `redisState="HEALTHY"`.
- **L2 Redis Unavailable / Down**:
  - Returns `UP` with `status="DEGRADED"`, `tier="L1_LOCAL_FALLBACK"`, `redisState="UNREACHABLE"`.
  - Logs warning with sanitized message and avoids throwing exceptions.
- **Cache Disabled**:
  - Returns `UP` with `status="DISABLED"`.

### 3.4 `SearchIngestionHealthIndicator` (`searchIngestionHealthIndicator`)
Event ingestion and tombstone monitoring.
- **Attributes**:
  - `status`: `"ACTIVE"`
  - `dltRoutingEnabled`: boolean flag indicating whether poisoned messages route to dead-letter topics.
  - `processedInboxEvents`: count of idempotently processed events in `search_inbox_events`.
  - `activeTombstones`: count of active anti-resurrection tombstones in `search_tombstones`.
  - `antiResurrectionProtection`: `"ENGAGED"`

## 4. Operational Degradation Policy

| Scenario | Component Impact | Platform Status | Traffic Behavior |
|---|---|---|---|
| OpenSearch Cluster Outage | Engine unreachable | UP (Degraded) | Requests served via PostgreSQL local projection store |
| Redis Cluster Outage | L2 cache unreachable | UP (Degraded) | Queries served via L1 memory cache and direct backend |
| Kafka Cluster Outage | Ingestion paused | UP (Degraded) | Search queries continue reading cached/projected data |
| Database Unavailable | Authoritative store down | DOWN | Service reports DOWN to restart unhealthy pod |

