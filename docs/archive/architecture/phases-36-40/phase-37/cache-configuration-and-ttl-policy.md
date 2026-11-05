# Module 37 — Cache Configuration and TTL Policy

## 1. Overview

Effective distributed caching balances low latency reads against staleness risks. Without randomized jitter and maximum TTL ceilings, simultaneous expirations cause database load spikes (cache stampedes). This document specifies the TTL configuration policies, jitter algorithms, and negative caching rules managed in `distributed_cache_policies`.

---

## 2. Policy Configuration Schema

The table `distributed_cache_policies` provides declarative governance:

```sql
CREATE TABLE distributed_cache_policies (
    namespace VARCHAR(100) PRIMARY KEY,
    service_name VARCHAR(100) NOT NULL,
    domain VARCHAR(100) NOT NULL,
    canonical_source VARCHAR(100) NOT NULL,
    default_ttl_seconds BIGINT NOT NULL DEFAULT 300,
    max_ttl_seconds BIGINT NOT NULL DEFAULT 3600,
    jitter_ratio NUMERIC(4,2) NOT NULL DEFAULT 0.15,
    allow_negative_caching BOOLEAN NOT NULL DEFAULT FALSE,
    negative_ttl_seconds BIGINT NOT NULL DEFAULT 60,
    tenant_isolated BOOLEAN NOT NULL DEFAULT TRUE,
    eviction_eligible BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);
```

---

## 3. Registered Baseline Policies

| Namespace | Service Name | Default TTL | Max TTL | Jitter | Negative Cache | Negative TTL | Tenant Isolated |
|:---|:---|:---|:---|:---|:---|:---|:---|
| `hirr:recruitment:v1` | `recruitment-service` | 300s (5m) | 1,800s (30m) | 15% | True | 60s | True |
| `hirr:billing:v1` | `billing-service` | 600s (10m) | 3,600s (1h) | 10% | False | 60s | True |
| `hirr:recommendation:v1` | `recommendation-service` | 900s (15m) | 7,200s (2h) | 20% | True | 60s | True |
| `hirr:auth:v1` | `auth-service` | 86,400s (24h) | 604,800s (7d) | 5% | False | 60s | False |
| `hirr:search:v1` | `search-service` | 180s (3m) | 900s (15m) | 15% | True | 60s | False |
| `hirr:notification:v1` | `notification-service` | 600s (10m) | 3,600s (1h) | 10% | False | 60s | True |
| `hirr:company:v1` | `company-service` | 600s (10m) | 3,600s (1h) | 10% | False | 60s | True |

---

## 4. Jitter Algorithm

To eliminate synchronized bulk cache expiration, `DistributedCacheManagerServiceImpl` calculates a randomized jittered duration for every cached entry:

$$TTL_{actual} = \min\left(TTL_{max}, \max\left(10, \text{round}\left(TTL_{default} \times \left(1 + \mathcal{U}(-jitterRatio, +jitterRatio)\right)\right)\right)\right)$$

Where $\mathcal{U}(-r, +r)$ is a uniform pseudo-random real number drawn from `ThreadLocalRandom.current()`.

### Example (Default TTL 300s, Jitter 0.15):
- The calculated TTL varies uniformly between $255\text{ seconds}$ and $345\text{ seconds}$, staggering cache reloads smoothly across the time domain.

---

## 5. Negative Caching Strategy

When an entity is not found in PostgreSQL (`Optional.empty()`):
1. If `allow_negative_caching == true`:
   - Store sentinel value `__HYRR_NEGATIVE_SENTINEL__` in Redis.
   - Assign bounded short TTL (e.g. 60 seconds).
   - Subsequent requests for the non-existent key immediately return `Optional.empty()` from cache without probing PostgreSQL.
2. If `allow_negative_caching == false`:
   - No entry is placed in Redis. The request misses again on the next read.

