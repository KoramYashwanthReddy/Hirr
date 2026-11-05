# Module 37 — Cache Stampede and Performance Protection

## 1. Overview

A cache stampede (or "thundering herd") occurs when a popular cached key expires, and thousands of concurrent client requests observe a cache miss at the exact same millisecond. If all concurrent threads query the underlying relational database simultaneously, the database connection pool is instantly exhausted, leading to 504 Gateway Timeouts and database failure.

This document describes the request coalescing (single-flight) mechanism and performance protection safeguards built into HirrApp.

---

## 2. In-Flight Request Coalescing (Single-Flight Execution)

`DistributedCacheManagerServiceImpl` implements request coalescing using non-blocking asynchronous futures:

```java
private final ConcurrentHashMap<String, CompletableFuture<Optional<?>>> inFlightLoads = new ConcurrentHashMap<>();
```

### Execution Flow:

```mermaid
sequenceDiagram
    autonumber
    participant ThreadA as Thread A (First Miss)
    participant ThreadB as Thread B (Concurrent Miss)
    participant ThreadC as Thread C (Concurrent Miss)
    participant Coalescer as inFlightLoads Map
    participant DB as PostgreSQL Canonical DB
    participant Redis as Redis Cache

    ThreadA->>Coalescer: computeIfAbsent(key, CompletableFuture.supplyAsync)
    ThreadB->>Coalescer: get existing CompletableFuture(key)
    ThreadC->>Coalescer: get existing CompletableFuture(key)
    
    Note over ThreadA,DB: Only Thread A executes DB loader
    ThreadA->>DB: Query Canonical Table
    DB-->>ThreadA: Return Entity Result
    ThreadA->>Redis: Set Key with Jittered TTL
    ThreadA->>Coalescer: Complete Future
    
    ThreadA-->>ThreadA: Return Value
    ThreadB-->>ThreadB: Return Shared Value from Future
    ThreadC-->>ThreadC: Return Shared Value from Future
```

### Key Advantages:
1. **Bounded DB Concurrency**: Exactly one database query executes per uncached key regardless of incoming traffic burst size.
2. **Deterministic Timeouts**: Calls to `future.get(5, TimeUnit.SECONDS)` protect worker threads from deadlocks or hanging database queries.
3. **Safe Memory Reclamation**: The coalescing future is guaranteed to be removed in the `finally` block via `inFlightLoads.remove(cacheKey, future)`.

---

## 3. Negative Cache Protection Against Penetration Attacks

When malicious or malfunctioning clients query non-existent IDs (e.g. `job-9999999`), standard cache-aside logic results in repeated database misses and expensive queries.

With Negative Caching enabled:
- The sentinel `__HYRR_NEGATIVE_SENTINEL__` is cached with a bounded 60-second TTL.
- Subsequent probes within the 60-second window hit Redis and return `Optional.empty()` in $< 1\text{ ms}$, entirely shielding PostgreSQL from cache penetration attacks.

