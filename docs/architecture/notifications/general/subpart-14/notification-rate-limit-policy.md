# Notification Rate Limit Policy Architecture

## 1. Overview & Distinction from Usage Quotas

An enterprise notification system must distinguish between **rate limits** and **usage quotas**:

| Dimension | Rate Limiting | Subscription Usage Quotas |
|---|---|---|
| **Objective** | Prevents system overload, burst abuse, and denial-of-service | Enforces commercial entitlement and monetized volume caps |
| **Window Scope** | Short sliding windows (e.g. 1 second, 1 minute) | Billing cycle or calendar periods (e.g. daily, monthly) |
| **Storage Engine** | Atomic Redis in-memory cache with bounded local fallback | Durable PostgreSQL tables with ACID constraints |
| **Reset Behavior** | Automatic rolling expiration upon window elapsed | Periodic billing cycle boundary reset |
| **Response Code** | HTTP `429 Too Many Requests` | HTTP `403 Forbidden` (`USAGE_LIMIT_REACHED`) |

---

## 2. Configured Rate Limiting Tiers

The notification platform defines 7 canonical rate-limiting tiers configured in `NotificationRateLimitProperties`:

| Rate Limit Policy Key | Target Scenarios | Request Limit | Window Duration | Burst Capacity |
|---|---|---|---|---|
| `RATE_LIMIT_CRITICAL_SECURITY` | Password resets, account security alerts, 2FA | 30 requests | 60 seconds | 10 |
| `RATE_LIMIT_STANDARD_TRANSACTIONAL` | Application updates, interview scheduling | 120 requests | 60 seconds | 30 |
| `RATE_LIMIT_TIMELY_REMINDER` | Time-sensitive interview & calendar countdowns | 60 requests | 60 seconds | 15 |
| `RATE_LIMIT_GOVERNANCE` | Verification case transitions, KYC SLAs | 60 requests | 60 seconds | 15 |
| `RATE_LIMIT_WEBHOOK_DISPATCH` | Outbound customer ATS/HRIS webhook dispatches | 300 requests | 60 seconds | 50 |
| `RATE_LIMIT_LOW_PRIORITY_BATCH` | Activity digests, system announcements | 30 requests | 60 seconds | 5 |
| `RATE_LIMIT_REALTIME` | Active browser WebSocket/SSE event signaling | 200 requests | 60 seconds | 50 |

---

## 3. Scoping & Key Construction

To enforce tenant isolation and prevent cross-tenant interference:
1. **Tenant Scope:** `ratelimit:tenant:{tenantId}:{featureKey}`
   - Guarantees that high traffic from Tenant A never impacts Tenant B's throughput.
2. **User Scope:** `ratelimit:user:{userId}`
   - Protects individual user accounts from compromised credential abuse.
3. **Endpoint Scope:** `ratelimit:endpoint:{path}`
   - Throttles anonymous or public entry paths.

---

## 4. Redis Lua Script & Local Fallback

- **Distributed Atomic Lua Script:**
  ```lua
  local key = KEYS[1]
  local limit = tonumber(ARGV[1])
  local window = tonumber(ARGV[2])
  local cost = tonumber(ARGV[3]) or 1

  local current = redis.call('INCRBY', key, cost)
  if current == cost then
      redis.call('EXPIRE', key, window)
  else
      local ttl = redis.call('TTL', key)
      if ttl == -1 then
          redis.call('EXPIRE', key, window)
      end
  end

  local remaining = limit - current
  local allowed = current <= limit
  local ttl = redis.call('TTL', key)
  if ttl < 0 then ttl = window end

  return { allowed and 1 or 0, remaining >= 0 and remaining or 0, ttl }
  ```
- **Resilient Bounded Local Fallback (`BoundedNotificationLocalRateLimiter`):**
  When Redis is unavailable or unconfigured, the limiter falls back to an in-memory sliding-window counter backed by a bounded LRU cache (capped at 1,000 keys) to prevent memory exhaustion while maintaining local protection.

---

## 5. API Response Contract

When a request exceeds the limit, the platform returns HTTP `429 Too Many Requests` with RFC-compliant headers:
- `Retry-After: <seconds>` (e.g. `60`)
- `RateLimit-Limit: <tier_limit>`
- `RateLimit-Remaining: 0`
- `RateLimit-Reset: <window_seconds>`

