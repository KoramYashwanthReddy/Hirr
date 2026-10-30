# Resource Management, Thread Pools, and Concurrency Bounding

## 1. HikariCP Database Connection Pool
- **Maximum Pool Size**: 20 connections (`HIKARI_MAX_POOL_SIZE`)
- **Minimum Idle**: 5 connections (`HIKARI_MIN_IDLE`)
- **Idle Timeout**: 300,000 ms (5 minutes)
- **Connection Timeout**: 30,000 ms (30 seconds)
- **Max Lifetime**: 1,800,000 ms (30 minutes)
- **Rationale**: Bounding pool size to 20 prevents PostgreSQL connection thread thrashing during concurrent load spikes.

## 2. Lettuce Redis Connection Pool
- **Max Active**: 16 (`REDIS_POOL_MAX_ACTIVE`)
- **Max Idle**: 8 (`REDIS_POOL_MAX_IDLE`)
- **Min Idle**: 2 (`REDIS_POOL_MIN_IDLE`)
- **Max Wait**: 2,000 ms
- **Command Timeout**: 2,000 ms
- **Rationale**: Fast timeouts prevent servlet threads from blocking if Redis becomes unresponsive.

## 3. Asynchronous Task & Consumer Concurrency
- `RecruitmentCacheInvalidationConsumer` operates within the bounded consumer inbox worker pool.
- Invalidation tasks execute asynchronously and idempotently without holding database locks.

