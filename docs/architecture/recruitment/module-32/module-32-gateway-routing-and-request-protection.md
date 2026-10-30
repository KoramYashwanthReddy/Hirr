# Module 32: Gateway Routing & Request Protection

## 1. Request Protection Mechanisms
The API Gateway acts as the first line of defense against network and protocol-level abuse:

1. **Direct Internal Route Quarantining:**
   - External clients attempting direct access to `/internal/**` are blocked by `GatewayHeaderSanitizationFilter` when `blockDirectInternalAccess` is enabled, returning HTTP 403 (`FORBIDDEN_INTERNAL_ROUTE`).
2. **HTTP Response Splitting / Header Injection Defense:**
   - Header values are sanitized by removing all carriage return (`\r`) and line feed (`\n`) characters in `SanitizedHeaderHttpServletRequestWrapper`.
3. **Open Proxy Prevention:**
   - `GatewayForwardingService` resolves destinations strictly against registered `GatewayRouteDefinition` entities in `GatewayRouteRegistry`. Arbitrary dynamic destination URLs requested by callers are rejected.
4. **Resilience Boundaries:**
   - Timeouts are strictly bounded (`defaultConnectTimeoutMs: 3000`, `defaultReadTimeoutMs: 5000`).
   - Downstream service degradation triggers circuit breaker fallback rather than cascading thread starvation.

---

## 2. Ingress & Egress Header Policy

| Header Name | Ingress Handling (External -> Gateway) | Egress Handling (Gateway -> Downstream) |
| :--- | :--- | :--- |
| `Authorization` | Preserved for JWT authentication | Forwarded if downstream requires end-user context |
| `X-Tenant-ID` | **Stripped** (Unverified) | Forwarded with verified `TenantContextHolder` value |
| `X-Caller-Service` | **Stripped** (Unverified) | Added as `hirrapp-monolith` |
| `X-Internal-Service-Key` | **Stripped** (Unverified) | Added from secure server configuration |
| `X-Request-ID` | Sanitized or generated via `CorrelationContext` | Propagated downstream |
| `X-Correlation-ID` | Sanitized or generated via `CorrelationContext` | Propagated downstream |
| `traceparent` | Validated against W3C Trace Context spec | Propagated downstream |
| `X-Forwarded-For` | Evaluated against trusted proxies | Updated with caller IP |
| Hop-by-Hop Headers | Handled locally | **Stripped** (`Connection`, `Keep-Alive`, `Upgrade`) |

