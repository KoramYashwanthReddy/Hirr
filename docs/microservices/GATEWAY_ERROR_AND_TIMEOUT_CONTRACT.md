# Gateway Error & Timeout Contract

**Module:** 13 of 50  
**Phase:** C — API Gateway, Security & Traffic Management  
**Author:** Principal API Governance Specialist & Frontend Architect  
**Status:** ACTIVE  
**Enforcement Layer:** `hyrrapp-gateway` (`GatewayDispatcherController`, `GatewayForwardingService`)

---

## 1. Unified Gateway Error Contract

All error responses originating from the API Gateway adhere to the standardized `GatewayErrorResponse` schema:

```json
{
  "timestamp": "ISO-8601 UTC Instant",
  "status": 504,
  "error": "Gateway Timeout",
  "code": "GATEWAY_UPSTREAM_TIMEOUT",
  "message": "Upstream service timed out waiting for response from: core",
  "path": "/api/auth/login",
  "correlationId": "req_84e1b2..."
}
```

---

## 2. Status Code & Error Code Mapping Matrix

| Scenario | HTTP Status | Error Code | Example Message | Diagnostic Headers |
|---|---|---|---|---|
| **Upstream Read/Response Timeout** | `504 Gateway Timeout` | `GATEWAY_UPSTREAM_TIMEOUT` | Upstream service timed out waiting for response from: {target} | `X-Correlation-Id` |
| **Upstream Connection Refusal / Connect Timeout** | `502 Bad Gateway` | `GATEWAY_ROUTING_FAILURE` | Gateway could not establish connection to target: {target} | `X-Correlation-Id` |
| **Unapproved Destination Target Requested** | `502 Bad Gateway` | `GATEWAY_INVALID_TARGET` | Target destination is not an approved backend service: {target} | `X-Correlation-Id` |
| **Routing Loop Detected (Self-Forward)** | `502 Bad Gateway` | `GATEWAY_LOOP_PREVENTED` | Route target loop detected for: {routeId} | `X-Correlation-Id` |
| **Request Payload Exceeds Route Cap** | `413 Payload Too Large` | `PAYLOAD_TOO_LARGE` | Request payload exceeds allowed limit of {bytes} bytes for route: {routeId} | `X-Correlation-Id` |
| **Request URI Exceeds 2048 Chars** | `414 URI Too Long` | `URI_TOO_LONG` | Request URI exceeds maximum allowed length of 2048 characters | `X-Correlation-Id` |
| **Request Headers Exceed 16 KB** | `431 Request Header Fields Too Large` | `HEADERS_TOO_LARGE` | Request headers exceed maximum allowed size of 16384 bytes | `X-Correlation-Id` |
| **Outbound Concurrency Capacity Exhausted** | `503 Service Unavailable` | `GATEWAY_CAPACITY_EXHAUSTED` | Gateway concurrency capacity exhausted for target: {target} | `Retry-After: 2`<br>`X-Correlation-Id` |
| **Circuit Breaker Open on Downstream** | `503 Service Unavailable` | `CIRCUIT_BREAKER_OPEN` | Target service is temporarily unavailable (circuit open): {target} | `Retry-After: {seconds}`<br>`X-Correlation-Id` |
| **Direct External Call to `/internal/**`** | `403 Forbidden` | `GATEWAY_FORBIDDEN` | Direct external access to internal endpoints is blocked | `X-Correlation-Id` |
| **Missing Bearer Token on Protected Route** | `401 Unauthorized` | `GATEWAY_UNAUTHORIZED` | Authentication required: Missing or empty Authorization Bearer token | `X-Correlation-Id` |
| **Unregistered Route Path** | `404 Not Found` | `GATEWAY_ROUTE_NOT_FOUND` | No gateway route registered for path: {path} | `X-Correlation-Id` |

---

## 3. Security Sanitization Rules

In compliance with enterprise security requirements:
1. **Zero Stack Traces:** Stack traces are logged internally at `WARN` or `ERROR` level, but are NEVER returned to the caller.
2. **Zero Internal Hostnames / IPs:** Hostnames (e.g. `ip-10-0-1-5.internal`), container DNS names (`hyrrapp-core.default.svc.cluster.local`), and internal ports (`8081`, `5432`) are omitted from public error messages. Only logical service names (e.g. `core`, `billing`) are returned.
3. **Correlation Tracking:** The `correlationId` is consistently included in both the HTTP header `X-Correlation-Id` and the JSON response payload to facilitate customer support and tracing without exposing internal state.
