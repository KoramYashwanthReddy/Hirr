# Redis Rate Limit Key Schema & Namespacing

**Module:** 12 of 50  
**Phase:** Security & Edge Infrastructure  
**Author:** Principal Redis Specialist & API Gateway Security Engineer  
**Status:** ACTIVE  
**Key Prefix Convention:** `hirr:rate:edge:{tier}:{identityType}:{identity}`

---

## 1. Key Schema Specification

Distributed edge rate limit counters in Redis follow a strictly normalized, bounded, and namespaced key schema:

```
hirr:rate:edge:{tier}:{identityType}:{identity}
```

### 1.1 Key Tokens & Components
- **Namespace:** `hirr:rate:edge`  
  Isolates Gateway edge rate-limit keys from core application caches (`hirr:cache:...`), session tokens, and legacy monolithic counters (`hirr:rate:api:...`).
- **Tier:** `{tier}`  
  One of the bounded policy tiers: `auth`, `search`, `upload`, `admin`, or `standard`.
- **Identity Type:** `{identityType}`  
  Either `user` (for authenticated callers) or `ip` (for anonymous clients).
- **Identity:** `{identity}`  
  - For `user`: The numeric database ID (e.g. `101`, `2048`) extracted from the validated JWT claims.
  - For `ip`: The normalized IPv4 or IPv6 string resolved via `ClientIpResolver` (e.g. `203.0.113.195`).

### 1.2 Concrete Key Examples
| Caller Context | Target Route | Tier | Identity Type | Generated Redis Key | TTL |
|---|---|---|---|---|---|
| Authenticated User ID 501 | `POST /api/auth/refresh` | `auth` | `user` | `hirr:rate:edge:auth:user:501` | 60s |
| Anonymous Client | `POST /api/auth/login` | `auth` | `ip` | `hirr:rate:edge:auth:ip:198.51.100.22` | 60s |
| Authenticated User ID 102 | `GET /api/jobs/search?q=java` | `search` | `user` | `hirr:rate:edge:search:user:102` | 60s |
| Anonymous Visitor | `GET /api/v1/jobs` | `standard` | `ip` | `hirr:rate:edge:standard:ip:203.0.113.5` | 60s |
| Admin User ID 999 | `DELETE /api/admin/users/12` | `admin` | `user` | `hirr:rate:edge:admin:user:999` | 60s |

---

## 2. Cardinality & Abuse Safeguards

### 2.1 No Query Parameter Cardinality Explosion
Malicious actors frequently attempt to flood Redis keyspaces by injecting pseudo-random query parameters (e.g., `GET /api/jobs?cachebust=192837482`).
- **Safeguard:** In HirrApp, request URLs and query strings are **never** appended to Redis keys. The tier categorizes the route, and the key depends solely on the caller's validated identity (`user:<id>` or `ip:<address>`). Even if an attacker sends 1,000,000 requests with unique query strings, all requests map to the identical Redis key: `hirr:rate:edge:standard:ip:{attackerIp}`.

### 2.2 Header Sanitization & Anti-Spoofing
- Untrusted headers such as `X-User-Id` or `X-User-Roles` sent by external callers are stripped at the gateway (Module 10).
- Forwarded headers (`X-Forwarded-For`) are validated against `ClientIpResolver` with strict hop-count tracking (`trustedProxyHops`) and character validation. If malformed characters (e.g. `\r\n` or script injections) are detected, the resolver falls back securely to `request.getRemoteAddr()`.

### 2.3 Strict Data Hygiene: No PII or Raw Secrets in Keys
- Raw JWT tokens, bearer credentials, email addresses, passwords, phone numbers, or user full names are **strictly forbidden** in Redis keys.
- Authenticated identities use immutable numeric IDs (`user:{userId}`).

---

## 3. TTL Strategy & Memory Management

- **Time-to-Live (TTL):** Every counter key is initialized with a TTL equal to the policy window duration (default: 60 seconds).
- **Atomic TTL Retention:** The atomic Redis Lua script checks `redis.call('TTL', key)`. If the key is new (TTL = -1), it invokes `redis.call('EXPIRE', key, windowSeconds)`. Existing TTLs are preserved to guarantee exact window expiration without reset glitches.
- **Maxmemory Policy:** Redis clusters deployed for HirrApp rate limiting should be configured with `maxmemory-policy volatile-lru` or `allkeys-lru` to evict expiring keys cleanly in the unlikely event of memory pressure.
