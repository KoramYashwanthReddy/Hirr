# Gateway Trust Boundary & Identity Propagation

## 1. Architectural Trust Model

In HirrApp's microservices architecture, the API Gateway defines the **Perimeter Trust Boundary**.
External callers inhabit an untrusted zone; internal services and the monolith core reside in a protected internal network zone.

```
+-------------------------------------------------------------+
| UNTRUSTED EXTERNAL ZONE                                      |
| Inbound Browser / Mobile Clients                            |
| Headers: [Authorization: Bearer <jwt>], [Spoofed X-Headers] |
+-------------------------------------------------------------+
                              |
                              v
+-------------------------------------------------------------+
| API GATEWAY PERIMETER (services/hyrrapp-gateway)            |
| 1. GatewayHeaderSanitizationFilter strips spoofed X-Headers |
| 2. GatewayJwtValidator verifies HMAC signature & expiration |
| 3. GatewayDispatcherController evaluates role metadata      |
| 4. GatewayForwardingService constructs trusted headers      |
+-------------------------------------------------------------+
                              |
           +------------------+------------------+
           | (Trusted Internal Service Calls)     |
           v                                     v
+-----------------------+             +-----------------------+
| Extracted Services    |             | Monolith Core         |
| (Billing, Notif, etc.)|             | (Port 8081)           |
| Headers Injected:     |             | Headers Injected:     |
| - X-Internal-Key      |             | - X-Internal-Key      |
| - X-Caller-Service    |             | - X-Caller-Service    |
| - X-Authenticated-User|             | - X-Authenticated-User|
| - X-User-Id           |             | - X-User-Id           |
| - X-User-Roles        |             | - X-User-Roles        |
| - X-Correlation-ID    |             | - X-Correlation-ID    |
| - Authorization       |             | - Authorization       |
+-----------------------+             +-----------------------+
```

---

## 2. Invariants of the Perimeter Trust Boundary

### 2.1 External Identity is Strictly Untrusted
Any identity header supplied by an external client is untrusted:
- An external caller sending `X-User-Roles: SUPER_ADMIN` or `X-User-Id: 1` must NEVER be accepted.
- [`SanitizedHeaderHttpServletRequestWrapper`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/SanitizedHeaderHttpServletRequestWrapper.java) intercepts every incoming request and strips all such headers before the application controller can inspect them.

### 2.2 Authoritative Identity Extraction
- The **ONLY** authoritative source of user identity at the perimeter is a cryptographically verified JWT token signed by `hyrrapp.jwt.secret`.
- Authoritative attributes extracted:
  - `subject` -> Maps to user username/email.
  - `userId` -> Maps to authoritative numeric account identifier.
  - `role` / `roles` -> Maps to authoritative role assignments.
  - `tenantId` -> Maps to company workspace identifier (when present).

---

## 3. Downstream Identity Propagation Strategy

When an external request is validated, the gateway uses a **Dual-Mode Propagation Strategy**:
1. **Preserved Original Bearer Token:**
   - The verified `Authorization: Bearer <token>` header is passed downstream to preserve complete backward compatibility with existing monolith Spring Security filters and internal JWT parsers.
2. **Injected Authoritative Identity Headers:**
   - For newly extracted microservices (such as `hyrrapp-billing-service` and `hyrrapp-notification-service`), [`GatewayForwardingService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayForwardingService.java) injects:
     - `X-Authenticated-User: <username>`
     - `X-User-Id: <userId>`
     - `X-User-Roles: <role>`
     - `X-Tenant-Id: <tenantId>` (if present)
     - `X-Caller-Service: hyrrapp-gateway`
     - `X-Internal-Service-Key: <internalSecretKey>`
3. **Internal Service Authentication:**
   - Downstream microservices enforce [`InternalServiceSecurityFilter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceSecurityFilter.java), validating `X-Internal-Service-Key` to verify that requests originated from trusted infrastructure rather than an external attacker bypassing the gateway.
