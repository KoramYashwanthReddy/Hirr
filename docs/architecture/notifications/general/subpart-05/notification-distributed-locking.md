# Module 37: Notification Distributed Locking & Scheduler Coordination

## 1. Principles of Distributed Mutual Exclusion
In a multi-replica microservices cluster, scheduled tasks (such as background notification job sweeping, digest generation, and retention cleanups) must avoid concurrent execution across instances while guaranteeing resilience against node crashes.

### Key Tenets:
1. **Atomic Acquisition**: Acquired via `SET lockKey lockValue NX PX expireMillis`.
2. **Unique Owner Identity**: Every lock handle carries a cryptographically random UUID concatenated with the node's worker ID (`UUID@workerId`).
3. **Atomic Owner-Verified Release**: Release MUST verify that the caller is still the current valid owner using a canonical Lua script:
   ```lua
   if redis.call('GET', KEYS[1]) == ARGV[1] then
       return redis.call('DEL', KEYS[1])
   else
       return 0
   end
   ```
4. **Stale Owner Protection**: If instance A holds a lock for 10s, stalls for 15s (causing lease expiry), and instance B acquires the lock, instance A's subsequent release will return `0` and will **never delete instance B's lock**.
5. **No Exactly-Once Fallacy**: A Redis distributed lock reduces cluster contention but does not guarantee exactly-once business semantics by itself. Downstream database fencing tokens (`fencingToken` in `scheduled_jobs`) enforce durable single-worker completion.

---

## 2. Lock Acquisition & Release Flow

```
Instance A                        Redis                         Instance B
    |                               |                               |
    |-- SET lockKey tokenA NX PX -->|                               |
    |<-- OK (Acquired) -------------|                               |
    |                               |<-- SET lockKey tokenB NX PX --|
    |                               |--- (nil / Lock Held) -------->|
    |                               |                               |
    | [Task Executing...]           |                               |
    |                               |                               |
    |-- Lua DEL if GET==tokenA ---->|                               |
    |<-- 1 (Released) --------------|                               |
```

---

## 3. Scheduler Coordination Model
In `BackgroundJobSchedulerService`:
1. Every 15 seconds, Spring's `@Scheduled` fires on each replica.
2. Before scanning the database, the replica calls:
   ```java
   try (NotificationLockHandle lock = lockService.acquireLock("scheduler", "sweep", 10)) {
       if (lock != null && !lock.isAcquired()) {
           log.debug("Another scheduler node holds the sweep lock; skipping this tick");
           return 0;
       }
       return doSweepAndExecuteDueJobs(batchSize);
   }
   ```
3. Only the lock winner executes the database claim query.
4. If Redis is unavailable or unconfigured, the lock service safely degrades:
   - In single-node environments, it falls back to an in-memory lock (`localHolderMap`).
   - If degraded, execution falls back to the database-level atomic claim query (`jobRepository.claimJobAtomic(...)` with lease expiry and fencing tokens), ensuring total cluster correctness.

