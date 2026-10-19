# HIRRAPP — MODULE 40: Redis Cache, Invalidation & Subscription Consistency Engine
## Architectural Specification & Guarantees

### 1. Architectural Philosophy & Source of Truth
Redis in HirrApp is an ephemeral, distributed, sub-millisecond caching and performance acceleration layer. **PostgreSQL remains the sole authoritative source of truth for all financial transactions, subscription records, payment validations, ownership contracts, and audit trails.**

### 2. Core Functional Requirements
1. **Cache-Aside Pattern**:
   - Cache misses query the authoritative PostgreSQL database.
   - Successful reads populate Redis with an explicit category-specific TTL.
2. **Deterministic Stale-Write Race Protection**:
   - Prevents late-finishing background reads from repopulating Redis with obsolete data when an administrative change occurs concurrently.
   - Multi-instance generation tokens ($G_1, G_2, \dots$) are atomically validated before committing any write to cache.
3. **The Super Admin Plan-Change Guarantee**:
   - When a plan price is changed (e.g. ₹999 to ₹1,499), catalog caches are invalidated and generation tokens incremented.
   - New checkouts query the authoritative pricing service and receive the updated price.
   - Existing subscriptions maintain their immutable contracted price snapshots and are never silently repriced.
4. **Tenant Isolation**:
   - Tenant-scoped cache keys (`hirr:billing:sub:v1:{id}`, `hirr:billing:entitlement:v1:{acc}:{feat}`) strictly enforce server-side account ownership verification.
5. **Outage Resilience & Fallback**:
   - When Redis is unavailable, the application falls back gracefully to in-memory caching and PostgreSQL without crashing, dropping errors, or failing open on financial operations.
