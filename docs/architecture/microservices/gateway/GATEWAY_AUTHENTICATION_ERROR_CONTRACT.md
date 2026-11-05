# Gateway Authentication Error Contract

## 1. Standard Error Schema

All authentication and authorization failures intercepted at the API Gateway perimeter produce a standardized JSON payload conforming to [`GatewayErrorResponse`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayErrorResponse.java):

```json
{
  "timestamp": "2026-10-24T18:40:25.457Z",
  "status": 401,
  "code": "GATEWAY_UNAUTHORIZED",
  "message": "Authentication required: Missing or empty Authorization Bearer token",
  "path": "/api/v1/jobs",
  "correlationId": "5026615a-123a-4f08-81f7-94518db84680"
}
```

---

## 2. Authentication & Authorization Error Codes

| HTTP Status | Error Code (`code`) | Trigger Condition | Sample Client Error Message |
| :--- | :--- | :--- | :--- |
| `401 Unauthorized` | `GATEWAY_UNAUTHORIZED` | Missing or blank Authorization header on protected route | `"Authentication required: Missing or empty Authorization Bearer token"` |
| `401 Unauthorized` | `GATEWAY_UNAUTHORIZED` | Malformed JWT string or invalid structure | `"JWT token structure is malformed"` |
| `401 Unauthorized` | `GATEWAY_UNAUTHORIZED` | Invalid cryptographic signature (wrong key or tampering) | `"JWT signature verification failed"` |
| `401 Unauthorized` | `GATEWAY_UNAUTHORIZED` | Expired token | `"JWT token has expired"` |
| `401 Unauthorized` | `GATEWAY_UNAUTHORIZED` | Token missing mandatory `sub` claim | `"JWT subject claim is required"` |
| `401 Unauthorized` | `GATEWAY_UNAUTHORIZED` | Disallowed algorithm (e.g. `none`, asymmetric) | `"JWT signing algorithm is not permitted: none"` |
| `403 Forbidden` | `GATEWAY_FORBIDDEN` | Caller lacks required role in `route.rolesAllowed` | `"Access denied: insufficient authority for route: admin"` |
| `403 Forbidden` | `FORBIDDEN_INTERNAL_ROUTE`| Direct external caller attempting to access `/internal/**` | `"Direct external access to internal service routes is prohibited"` |
| `502 Bad Gateway` | `GATEWAY_LOOP_PREVENTED` | Target route points back to `local` or `gateway` | `"Route target loop detected for: <routeId>"` |

---

## 3. Frontend Client Compatibility & Error Handling

HirrApp's Vanilla JavaScript frontend ([`httpClient.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/http-client.js) and [`error-normalizer.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/error-normalizer.js)) seamlessly handles these error payloads:
1. **HTTP 401 Interception:**
   - On receiving status `401`, `httpClient` invokes [`authManager.refreshToken()`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/auth-manager.js).
   - If token refresh succeeds, the original request is replayed transparently.
   - If token refresh fails, the user session is cleared and the browser redirects to `/login`.
2. **HTTP 403 Interception:**
   - Propagated as `ApiError` with code `GATEWAY_FORBIDDEN`, allowing the UI to present a permissions banner without crashing or looping.
3. **Data Protection Invariant:**
   - The gateway error response **NEVER** includes raw tokens, signing keys, internal database stack traces, or internal IP addresses.
