# Rate Limit HTTP Contract & Response Specification

**Module:** 12 of 50  
**Phase:** Security & Edge Infrastructure  
**Author:** Principal API Governance Specialist & Frontend Integration Architect  
**Status:** ACTIVE  
**Applies To:** External API Gateway (`hyrrapp-gateway`)

---

## 1. Response Status & Headers

### 1.1 Throttled Response (HTTP 429 Too Many Requests)
When an external caller exceeds the rate limit allocated for their route tier, the API Gateway terminates the request before downstream routing and immediately returns:

```http
HTTP/1.1 429 Too Many Requests
Content-Type: application/json
Retry-After: 60
X-RateLimit-Limit: 10
X-RateLimit-Remaining: 0
X-RateLimit-Reset: 60
X-RateLimit-Tier: auth
X-RateLimit-Degraded: false
```

### 1.2 Header Definitions
| Header Name | Type | Description |
|---|---|---|
| `Retry-After` | Integer (Seconds) | Conforms to RFC 6585 and RFC 7231. Specifies the number of seconds the caller must wait before retrying. |
| `X-RateLimit-Limit` | Integer | Total request quota granted for this route tier within the active time window. |
| `X-RateLimit-Remaining` | Integer | Remaining number of requests permitted before rate limiting is triggered. (0 when throttled). |
| `X-RateLimit-Reset` | Integer (Seconds) | Number of seconds remaining until the active window resets and quota is replenished. |
| `X-RateLimit-Tier` | String | Identifier of the matched rate-limit policy tier (`auth`, `search`, `upload`, `admin`, `standard`). |
| `X-RateLimit-Degraded`| Boolean | Indicates whether rate limiting is operating in in-memory degraded fallback (`true` or `false`). |

### 1.3 Permitted Requests (HTTP 200–299)
For all allowed requests, the gateway enriches the downstream response with current quota status headers so client applications can adjust request rates proactively:
- `X-RateLimit-Limit: 120`
- `X-RateLimit-Remaining: 114`
- `X-RateLimit-Reset: 42`
- `X-RateLimit-Tier: standard`

---

## 2. Standardized JSON Error Payload

Conforming strictly to HirrApp's `GatewayErrorResponse` contract (Module 06 and Module 09), the response body is formatted as follows:

```json
{
  "timestamp": "2026-10-24T14:15:30.125Z",
  "status": 429,
  "error": "Too Many Requests",
  "code": "RATE_LIMIT_EXCEEDED",
  "message": "Rate limit exceeded for tier 'auth'. Please retry after 60 seconds.",
  "path": "/api/auth/login",
  "requestId": "req_f81d4fae-7dec-11d0-a765-00a0c91e6bf6"
}
```

---

## 3. Frontend & Client Guidelines

1. **Handling HTTP 429:**
   - Single-Page Applications (SPA), mobile clients, and external integrations MUST inspect the `Retry-After` header.
   - Do NOT immediately retry requests in a tight loop.
2. **Exponential Backoff:**
   - Where automated retry is safe (idempotent `GET` requests only), use exponential backoff with jitter based on `Retry-After`.
   - Never automatically retry non-idempotent operations (`POST /api/jobs/apply`, payment transactions) to avoid duplicate records.
3. **User Experience:**
   - On throttled login or search actions, show a user-friendly toast notification: *"Too many requests. Please wait X seconds before trying again."*
