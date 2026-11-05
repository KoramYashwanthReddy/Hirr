# Gateway Forwarding Compatibility

## 1. Request & Response Forwarding Architecture

In HirrApp, request forwarding is handled by [`GatewayForwardingService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayForwardingService.java).
Requests are forwarded via Spring's modern, non-blocking `RestClient` configured with explicit connection and read timeouts.

```
+----------------+       +-------------------+       +-----------------------+
| Inbound Client | ----> | GatewayDispatcher | ----> | GatewayForwardingSvc  |
+----------------+       +-------------------+       +-----------------------+
                                                                |
                                                                v
                                                     +-----------------------+
                                                     | Target Microservice   |
                                                     | (or Monolith Core)    |
                                                     +-----------------------+
```

---

## 2. Verified Forwarding Behaviors

### 2.1 HTTP Method & Path Preservation
- **Method Preservation:** Supported methods (GET, POST, PUT, DELETE, PATCH, OPTIONS) are passed verbatim to the target downstream service.
- **Path Transformation:** The full request URI (including sub-paths and path variables) is forwarded intact without stripping prefixes unless specifically re-written.
- **Query Parameter Preservation:**
  - `GatewayDispatcherController` extracts `request.getQueryString()` and appends it cleanly to the forwarding sub-path (`subPath = uri + "?" + queryString`).
  - Tested with pagination (`page=0&size=20`), search queries (`q=java&location=remote`), and filtering parameters.

### 2.2 Header Handling & Hop-by-Hop Stripping
- **Hop-by-Hop Headers:** Standard connection-specific headers (`Connection`, `Keep-Alive`, `Proxy-Authenticate`, `Transfer-Encoding`, `Upgrade`) are stripped to prevent HTTP/1.1 smuggling and protocol violations.
- **Trusted Upstream Headers Injected:**
  - `X-Correlation-ID`: Injected from `CorrelationContext` (or preserved if W3C traceparent exists).
  - `X-Caller-Service`: Explicitly set to `hyrrapp-gateway`.
  - `X-Forwarded-For`: Injected with client IP address (`request.getRemoteAddr()`).
- **Untrusted Inbound Headers Stripped:**
  - Spoofed internal headers (`X-Internal-Service-Key`, `X-Tenant-ID`, `X-Caller-Service`) arriving on public ports are purged by `GatewayHeaderSanitizationFilter`.
- **Authorization Header:**
  - Preserved verbatim (`Bearer <JWT>`) and forwarded to target services for authentication validation.

### 2.3 Body & Content-Type Handling
- **Binary & JSON Payloads:** Request body is captured as `byte[]` and passed directly with the inbound `Content-Type` header (e.g. `application/json`, `application/x-www-form-urlencoded`).
- **Multipart Form Data:**
  - Multipart submissions (e.g., candidate resume upload on `/api/jobs/{id}/apply` or branding logo upload on `/api/company/{id}/branding/logo`) are streamed safely without parsing or truncation.

### 2.4 Error Handling & Downstream Connectivity Failures
- **Unreachable Downstream Services:**
  - When a target service (such as `hyrrapp-billing-service` on port 8083) is offline or unreachable:
    1. Retried up to 3 times by `RetryPolicy` with exponential backoff (100ms, 200ms, 400ms).
    2. Trips the `CircuitBreaker` after 5 consecutive failures.
    3. Returns structured HTTP 502 Bad Gateway:
       ```json
       {
         "timestamp": "2026-10-24T18:27:16.895Z",
         "status": 502,
         "code": "GATEWAY_ROUTING_FAILURE",
         "message": "Downstream service unavailable: billing",
         "path": "/api/v1/billing/plans",
         "correlationId": "..."
       }
       ```
- **Loopback Prevention:**
  - If a route targets `local` or `gateway`, the dispatcher immediately halts execution and returns HTTP 502 `GATEWAY_LOOP_PREVENTED`.
- **Internal Route Protection:**
  - External calls attempting to invoke `/internal/**` directly return HTTP 403 `FORBIDDEN_INTERNAL_ROUTE`.
