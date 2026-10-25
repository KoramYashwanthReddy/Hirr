# Gateway Header Sanitization Policy

## 1. Perimeter Header Security Objectives

1. Prevent HTTP Request Smuggling, Carriage Return / Line Feed (CRLF) header injection, and parameter tampering.
2. Purge untrusted client-supplied identity, authorization, and internal service credential headers.
3. Strip standard HTTP hop-by-hop headers before proxying to downstream targets.
4. Allowlist legitimate application and cross-cutting tracing headers.

---

## 2. Inbound Header Sanitization Matrix

The following table catalogs how the API Gateway processes inbound request headers received from external callers:

| Header Name | Inbound Handling | Action Rationale |
| :--- | :--- | :--- |
| `X-Internal-Service-Key` | **STRIPPED** | Prevents external callers from forging internal service credentials. |
| `X-Internal-Key` | **STRIPPED** | Legacy internal service key alias. |
| `X-Caller-Service` | **STRIPPED** | Prevents caller service impersonation. |
| `X-Tenant-ID` | **STRIPPED** | Prevents cross-tenant data access bypass via forged header. |
| `X-User-Id` | **STRIPPED** | Prevents caller from claiming another user's numeric identity. |
| `X-User-Roles` | **STRIPPED** | Prevents privilege escalation to `SUPER_ADMIN` or `ADMIN`. |
| `X-User-Role` | **STRIPPED** | Singular role header alias. |
| `X-Authenticated-User` | **STRIPPED** | Prevents caller from claiming an arbitrary email or username. |
| `X-Auth-User` | **STRIPPED** | Legacy auth user header alias. |
| `X-Auth-Subject` | **STRIPPED** | Alternate auth subject header alias. |
| `X-Forwarded-User` | **STRIPPED** | Reverse-proxy user header alias. |
| `X-Workspace-Id` | **STRIPPED** | Prevents unauthorized workspace boundary switching. |
| `X-Gateway-Route` | **STRIPPED** | Prevents internal routing override. |
| `X-Gateway-Authenticated`| **STRIPPED** | Prevents forged perimeter authentication flag. |
| `Authorization` | **PRESERVED** | Preserved for Bearer token validation and downstream Spring Security. |
| `Content-Type` | **PRESERVED** | Preserved for request payload parsing (JSON, form data, multipart). |
| `Accept` | **PRESERVED** | Preserved for content negotiation. |
| `User-Agent` | **PRESERVED** | Preserved for client analytics and bot detection. |
| `X-Correlation-ID` | **PRESERVED / INJECTED** | Preserved if valid UUID, otherwise newly generated for request tracing. |
| `traceparent` | **PRESERVED / INJECTED** | W3C distributed tracing context. |

---

## 3. Hop-by-Hop Header Stripping

In accordance with RFC 7230 Section 6.1, [`GatewayForwardingService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayForwardingService.java) strips hop-by-hop headers from both inbound and outbound responses:
- `connection`
- `keep-alive`
- `proxy-authenticate`
- `proxy-authorization`
- `te`
- `trailer`
- `transfer-encoding`
- `upgrade`

---

## 4. CRLF Control Character Injection Defense

In [`SanitizedHeaderHttpServletRequestWrapper`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/SanitizedHeaderHttpServletRequestWrapper.java), every preserved header value is scrubbed to eliminate control characters:
```java
private String sanitizeHeaderValue(String value) {
    if (value == null) {
        return null;
    }
    return value.replace("\r", "").replace("\n", "");
}
```
This guarantees that malicious payloads cannot inject arbitrary HTTP headers or terminate the HTTP header section prematurely.
