# Module 32: Security Error Handling & Normalization

## 1. Centralized Error Normalization Architecture
Security error handling must balance client diagnostics with defensive information concealment:
- Attackers must not learn internal class names, database table names, SQL dialect, stack traces, or server version numbers from error responses.
- Legitimate clients need predictable JSON schemas, accurate HTTP status codes, and correlation IDs for troubleshooting.

HirrApp standardizes security error responses through `JwtAuthenticationEntryPoint`, `CustomAccessDeniedHandler`, and `GatewayErrorResponse`.

---

## 2. Standardized Security Status Codes

| HTTP Status | Trigger Condition | Handler | Error Code | Example Response Message |
| :--- | :--- | :--- | :--- | :--- |
| **`400 Bad Request`** | Malformed JWT structure, invalid signature encoding, missing required parameters | Exception Handler | `BAD_REQUEST` | "Malformed authentication token or invalid header format" |
| **`401 Unauthorized`** | Missing Bearer token, expired token, revoked session | `JwtAuthenticationEntryPoint` | `UNAUTHORIZED` | "Full authentication is required to access this resource" |
| **`403 Forbidden`** | Insufficient role, unauthorized tenant access, user token passed to internal API | `CustomAccessDeniedHandler` | `ACCESS_DENIED` | "Access denied: You do not have permission to access this resource" |
| **`429 Too Many Requests`** | Tiered rate limit exceeded | `RateLimitingFilter` | `RATE_LIMIT_EXCEEDED` | "Rate limit exceeded for auth. Please retry in 54 seconds." |
| **`502 Bad Gateway`** | Upstream remote microservice unreachable | `GatewayForwardingService` | `GATEWAY_UPSTREAM_ERROR` | "Failed to establish connection to upstream service" |
| **`504 Gateway Timeout`**| Upstream service failed to respond within timeout window | `GatewayForwardingService` | `GATEWAY_TIMEOUT` | "Upstream service timed out after 5000ms" |

---

## 3. Normalized JSON Response Payloads

### 3.1 Authentication Failure (HTTP 401)
```json
{
  "timestamp": "2026-10-29T10:00:00Z",
  "status": 401,
  "error": "Unauthorized",
  "code": "UNAUTHORIZED",
  "message": "Full authentication is required to access this resource",
  "path": "/api/recruitment/workflow",
  "correlationId": "req-98f2b311-654a"
}
```

### 3.2 Authorization Failure (HTTP 403)
```json
{
  "timestamp": "2026-10-29T10:00:00Z",
  "status": 403,
  "error": "Forbidden",
  "code": "ACCESS_DENIED",
  "message": "Access denied: You do not have permission to access this resource",
  "path": "/api/super-admin/tenants",
  "correlationId": "req-71a4f092-23c1"
}
```

### 3.3 Gateway Rejection (HTTP 403)
```json
{
  "timestamp": "2026-10-29T10:00:00Z",
  "status": 403,
  "code": "FORBIDDEN_INTERNAL_ROUTE",
  "message": "Direct external access to internal service routes is prohibited",
  "path": "/internal/v1/ping",
  "correlationId": "req-55c192f1-098e"
}
```

### 3.4 Defensive Invariants Enforced
- **Zero Stack Traces:** Stack traces are strictly logged server-side and never written to the HTTP response writer.
- **Header Leaks Prevented:** Internal hostnames, private IP addresses, and database connection metadata are stripped from error payloads.

