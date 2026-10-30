# Module 32: Gateway Architecture & Routing Design

## 1. Architectural Decision: Transitional In-Process Gateway
HirrApp adopts a **Transitional In-Process Gateway** design within the current modular monolith. This avoids the latency, infrastructure complexity, and network overhead of deploying a separate physical proxy process (such as a standalone Spring Cloud Gateway or Kong instance) while establishing full microservices routing contracts.

```
+-------------------------------------------------------------------------------------------------------+
|                                        PUBLIC INGRESS (Port 8080)                                      |
+-------------------------------------------------------------------------------------------------------+
                                                     |
                                                     v
+-------------------------------------------------------------------------------------------------------+
|                                    GATEWAY SECURITY FILTER CHAIN                                      |
|                                                                                                       |
|  1. SafeHttpLoggingFilter          -> Strips sensitive credentials from logs                          |
|  2. CorrelationFilter              -> Generates & propagates X-Request-ID, X-Correlation-ID           |
|  3. GatewayHeaderSanitizationFilter-> Drops forged X-Internal-*, X-Caller-*, X-Tenant-ID headers     |
|  4. RateLimitingFilter             -> Tiered Redis rate limiter by user identity / client IP          |
|  5. InternalServiceSecurityFilter  -> Enforces HMAC / Service JWT / Nonce replay checks on /internal/* |
|  6. ApiKeyAuthenticationFilter     -> Validates external integration API keys                         |
|  7. JwtAuthenticationFilter        -> Validates bearer tokens (HS256, iss, aud, typ != SERVICE)      |
|  8. TenantContextFilter            -> Resolves and bounds tenant context to current thread            |
|  9. PlatformMaintenanceFilter      -> Manages platform maintenance window states                      |
+-------------------------------------------------------------------------------------------------------+
                                                     |
                                                     v
+-------------------------------------------------------------------------------------------------------+
|                                       GATEWAY ROUTE REGISTRY                                          |
|                                                                                                       |
|  Matches URI -> Determines Destination Target ("local" DispatcherServlet vs "remote" HTTP upstream)   |
|  Validates Required Roles & Permissions Server-Side                                                   |
+-------------------------------------------------------------------------------------------------------+
                       |                                                   |
       [ Target: "local" in-process ]                      [ Target: "http://remote-service:8080" ]
                       |                                                   |
                       v                                                   v
         Spring Boot Controller Handlers                      GatewayForwardingService
      (Jobs, Applications, Recruitment)                 (Resilient RestClient with CircuitBreaker)
```

---

## 2. Gateway Route Registry Configuration
Authoritative routes are managed by `GatewayRouteRegistry` (`com.hyrrapp.gateway`):

| Route ID | Path Pattern | Target | Auth Required | Roles Allowed | Rate Limit Tier |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `auth` | `/api/auth/**` | `local` | False | `[]` | `auth` |
| `users` | `/api/users/**` | `local` | True | `[]` | `api` |
| `jobs` | `/api/jobs/**` | `local` | True | `[]` | `api` |
| `applications` | `/api/applications/**` | `local` | True | `[]` | `api` |
| `interviews` | `/api/interviews/**` | `local` | True | `[]` | `api` |
| `recruitment-workflows` | `/api/recruitment/**` | `local` | True | `ADMIN`, `SUPER_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | `api` |
| `recruitment-workflows-v1` | `/api/v1/recruitment/**` | `local` | True | `ADMIN`, `SUPER_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | `api` |
| `recruiter-routes` | `/api/recruiter/**` | `local` | True | `ADMIN`, `SUPER_ADMIN`, `RECRUITER` | `api` |
| `candidate-portal` | `/api/candidate/**` | `local` | True | `[]` (Authenticated Candidates) | `api` |
| `candidate-portal-v1` | `/api/v1/candidate/**` | `local` | True | `[]` (Authenticated Candidates) | `api` |
| `recruitment-consistency` | `/api/v1/recruiter/consistency/**` | `local` | True | `ADMIN`, `SUPER_ADMIN`, `RECRUITER` | `admin_reconciliation` |
| `recruitment-inbox` | `/api/v1/recruiter/consumer-inbox/**` | `local` | True | `ADMIN`, `SUPER_ADMIN`, `RECRUITER` | `api` |
| `superadmin` | `/api/super-admin/**` | `local` | True | `SUPER_ADMIN` | `api` |
| `admin` | `/api/admin/**` | `local` | True | `ADMIN`, `SUPER_ADMIN` | `api` |
| `internal` | `/internal/**` | `local` | True | `ROLE_INTERNAL_SERVICE` | `api` |

---

## 3. Remote Forwarding Design (`GatewayForwardingService`)
For any route configured with a remote target (e.g. `target: "http://hyrrapp-analytics:8080"`):
1. **Circuit Breaker & Bulkhead Protection:** Requests are wrapped in `ResilientInternalExecutor` to avoid thread exhaustion if an upstream service degrades.
2. **Hop-by-Hop Header Stripping:** Standard hop-by-hop headers (`Connection`, `Keep-Alive`, `Transfer-Encoding`, etc.) are stripped.
3. **Identity & Correlation Propagation:** `X-Correlation-ID`, `X-Request-ID`, `traceparent`, `X-Forwarded-For`, and verified `X-Tenant-ID` are forwarded to the downstream service.
4. **Service Credentials:** The gateway adds `X-Caller-Service: hirrapp-monolith` and internal authentication credentials.

