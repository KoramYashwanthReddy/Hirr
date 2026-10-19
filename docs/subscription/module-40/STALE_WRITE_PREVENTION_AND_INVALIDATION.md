# Stale-Write Race Condition Prevention & Cross-Instance Consistency

### The Stale-Fill Race Problem
1. **Request A** misses the cache and begins querying PostgreSQL for an old catalog or subscription state.
2. Concurrent **Administrator** publishes a new plan version or revokes an entitlement.
3. The invalidation engine executes and flushes the cache key in Redis.
4. **Request A** finishes its slow database read and issues a `SET` to Redis, accidentally restoring the obsolete pre-publication data!

### Generation Token Invalidation Solution
To eliminate this race condition deterministically without distributed locks:
1. Each cache category maintains a monotonic generation token $G$ in Redis (`hirr:billing:gen:v1:{category}`) backed durably by PostgreSQL (`billing_cache_generations`).
2. When **Request A** experiences a cache miss, it captures the current generation token: $G_{read} = G_{current}$.
3. When the **Administrator** updates the database, the transaction commits, and `bumpGeneration` atomically increments $G_{current} \leftarrow G_{current} + 1$.
4. When **Request A** attempts to populate Redis via `putPublishedCatalog` or `putEntitlement`, the cache layer checks:
   $$\text{if } G_{read} \neq G_{current} \implies \text{SUPPRESS WRITE}$$
5. The stale database read is immediately dropped, `staleWritesSuppressedCount` is incremented, and Redis remains clean!
