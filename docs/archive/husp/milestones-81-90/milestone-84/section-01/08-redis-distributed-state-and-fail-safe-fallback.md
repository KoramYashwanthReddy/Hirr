# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 08 — Redis Distributed State Management & Fail-Safe Local Fallback

---

### 1. The Distributed State Challenge

In a multi-node production deployment with dozens of Spring Boot application instances behind an API gateway or load balancer, rate limits and client restriction state cannot be kept solely in application memory:
* If a scraper sends 120 requests/minute distributed evenly across 6 backend instances, each instance observes only 20 requests/minute, allowing the scraper to evade per-instance limits.
* Conversely, if Redis suffers a network partition, cluster failover, or connectivity timeout, search capabilities for all recruiters must not crash with unhandled 500 exceptions, nor should the system completely "fail open" to unrestricted abuse.

---

### 2. Dual-Layer Architecture: Redis + Bounded In-Memory Fallback

HUSP addresses this with a resilient two-tier architecture:

```mermaid
flowchart TD
    Req[Incoming Search Request] --> Limiter[Rate Limit Evaluator]
    Limiter --> CheckRedis{Is Redis Available?}
    
    subgraph Tier1 [Tier 1: Distributed Redis Cluster]
        CheckRedis -->|Yes| RedisSortedSets[Redis Sliding Window Log (Sorted Sets)]
        RedisSortedSets --> UpdateTTL[Key Expiration TTL: 60s]
    end
    
    subgraph Tier2 [Tier 2: In-Memory Bounded Local Fallback]
        CheckRedis -->|Timeout / Conn Refused / Partition| CircuitBreaker[Circuit Breaker Trips]
        CircuitBreaker --> LocalMap[ConcurrentHashMap Sliding Window]
        LocalMap --> EvictionTask[Background Eviction Task (Window: 60s)]
    end
    
    UpdateTTL --> Result[Rate Limit Decision]
    EvictionTask --> Result
```

---

### 3. Redis Data Structures & Key Schemas

1. **Sliding-Window Rate Limit Keys**:
   - `Pattern`: `search:ratelimit:{endpoint}:{identifier}`
   - `Type`: Sorted Set (`ZSET`)
   - `Score`: Timestamp in epoch milliseconds (`System.currentTimeMillis()`)
   - `Member`: Unique nonce `timestamp:uuid`
   - `TTL`: 60 seconds (automatically pruned via `EXPIRE`)

2. **Active Restrictions Key**:
   - `Pattern`: `search:restrictions:active`
   - `Type`: Hash (`HMAP`)
   - `Field`: `actor:{actor_id}` or `ip:{client_ip}`
   - `Value`: JSON serialized `SearchRestrictionDto`

3. **Global Abuse Telemetry Counter**:
   - `Pattern`: `search:abuse:counters:{yyyyMMdd}`
   - `Type`: Hash (`HMAP`) storing counts for `EXCESSIVE_BURST`, `HARVESTING`, `AST_EXPLOSION`, etc.

---

### 4. Fail-Safe Fallback Implementation Pattern

In `SearchAbuseProtectionServiceImpl.java`, rate limit evaluation wraps Redis interactions with a fault-tolerant safety net:

```java
private boolean evaluateDistributedRateLimit(String key, int maxRequests, int windowSeconds) {
    try {
        if (redisTemplate != null && isRedisHealthy()) {
            return executeRedisSlidingWindow(key, maxRequests, windowSeconds);
        }
    } catch (Exception redisException) {
        log.warn("Redis rate limit evaluation failed: {}. Falling back to bounded in-memory bucket.", redisException.getMessage());
    }
    // Fail-safe bounded in-memory sliding window fallback
    return executeLocalSlidingWindow(key, maxRequests, windowSeconds);
}
```

### In-Memory Memory Safety Guard

The local fallback `ConcurrentHashMap` enforces strict memory boundaries:
* Entries older than `60` seconds are purged lazily on lookup or periodically via scheduled cleanup.
* Map size is bounded (e.g. maximum `50,000` keys). If capacity is reached, LRU entries are evicted to protect the JVM from Out-Of-Memory (OOM) conditions during large distributed Denial-of-Service attacks.

