# Module 32: Rate Limiting & Abuse Protection

## 1. Rate Limiting Architecture
HirrApp implements a tiered, risk-based rate limiting engine via `RateLimitingFilter` (`com.hyrrapp.config`), backed by Redis (`RedisRateLimitService`) with in-memory fallback.

---

## 2. Risk-Based Rate Limit Tiers

| Tier Name | Target Endpoints | Limit (Req / Min) | Rationale |
| :--- | :--- | :--- | :--- |
| `auth` | `/api/auth/login`, `/api/auth/register` | 10 | Prevents brute-force credential stuffing and password guessing |
| `job_apply` | `/api/v1/applications`, `/api/candidate/offers/*/accept` | 20 | Prevents automated bot applications and fraudulent offer acceptances |
| `job_mutation` | POST/PUT/PATCH/DELETE on jobs, `/api/recruitment/offers` | 30 | Prevents spam job creation and mass offer modifications |
| `job_search` | `/api/jobs/search`, `/api/v1/jobs/search` | 60 | Protects Elasticsearch / DB full-text search indexes |
| `admin_reconciliation` | `/api/v1/recruiter/consistency/reconcile/*` | 15 | Protects against heavy background reconciliation sweeps |
| `verif_upload` | `/api/recruitment/documents/upload` | 10 | Prevents storage exhaustion and oversized payload DOS |
| `api` | Standard API endpoints | 120 | Baseline capacity for normal recruiter and candidate browsing |

---

## 3. Rate Limit Key Derivation (Shared-IP Defense)
To prevent office NAT gateways or corporate proxies from causing denial-of-service for all legitimate users behind a shared IP:
1. `RateLimitingFilter.extractUserIdentifier()` extracts the candidate/recruiter email from the verified JWT.
2. If authenticated, the rate limit key is derived as:
   `user:<userEmail>`
3. If anonymous, the key falls back to the client IP:
   `ip:<clientIp>`
4. **Proxy Trust:** `X-Forwarded-For` is only trusted if the immediate socket `remoteAddr` matches configured `trustedProxies` (or localhost). External clients cannot spoof their IP address.

---

## 4. Response Headers & Rejection Behavior
- **Response Headers:**
  - `X-RateLimit-Limit`: Maximum requests permitted in window.
  - `X-RateLimit-Remaining`: Remaining allowance in current window.
  - `X-RateLimit-Reset`: Seconds until quota reset.
- **On Limit Exceeded:**
  - Returns HTTP `429 Too Many Requests`.
  - Sets `Retry-After: <seconds>`.
  - Emits normalized JSON error (`ErrorCode.RATE_LIMIT_EXCEEDED`).

