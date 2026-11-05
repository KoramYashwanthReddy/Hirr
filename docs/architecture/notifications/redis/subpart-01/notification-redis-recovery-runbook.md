# HirrApp Notification Service — Redis Recovery & Post-Restoration Cache Sanitization Runbook

## 1. Role of Redis in Notification Architecture
Redis 7.x serves as an ephemeral, high-throughput coordination layer for:
- **Distributed Rate Limiting**: Token bucket counters per tenant, company, and notification channel.
- **Deduplication Idempotency Windows**: Keys formatted as `notif:lock:*` preventing rapid duplicate dispatches.
- **Unread Count Acceleration**: Volatile cached counts formatted as `notif:unread:*` serving candidate dashboards.
- **Tenant Preference Cache**: Short-lived cached user preferences (`notif:pref:*`) reducing PostgreSQL read pressure.

## 2. Strict Safety Constraint: Non-Destructive Sanitization
Under strict HirrApp production reliability standards:
- **`FLUSHALL` and `FLUSHDB` ARE CATEGORICALLY BANNED** in all environments, scripts, runbooks, and automated tools.
- Unscoped wiping risks purging co-located session tokens, security rate-limit counters, and operational metrics.
- Cache sanitization MUST strictly use namespace-scoped scanning and deletion via `NotificationCacheReconstructionService`:
  - `notif:unread:*`
  - `notif:pref:*`
  - `notif:lock:*`

## 3. Post-Disaster Cache Invalidation Workflow
Following any database failover, restoration, or ungraceful replica promotion, Redis caches become stale relative to the authoritative database. The operator executes:

```bash
# Invoke safe cache reconstruction via Admin API
curl -X POST https://notification.hyrrapp.com/api/admin/observability/recovery/sanitize-caches \
  -H "Authorization: Bearer $ADMIN_JWT"
```

### Execution Mechanics
1. **Scoped Deletion**: Iterates through explicitly matched notification key prefixes using Redis `SCAN` (avoiding blocking `KEYS` commands in production).
2. **Selective Invalidation**: Clears unread aggregates and active deduplication locks while leaving unrelated tenant metadata intact.
3. **Lazy Warming**: Application services repopulate `notif:pref:*` and `notif:unread:*` upon first subsequent user request from PostgreSQL.
4. **Audit Logging**: Emits structured log events documenting exact key counts purged without service disruption.

