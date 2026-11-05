# INTERNAL IDENTITY PROPAGATION POLICY

**Document Version:** 1.0.0  
**Effective Date:** 2026-10-24  
**Applies To:** All HirrApp Inter-Service Requests & Gateway Forwarding  

---

## 1. Architectural Distinction: Workload vs. User Identity

A critical security principle established in Module 11 (AC-08 and AC-09) is the **strict segregation between Service Workload Identity and Delegated End-User Identity**:

```
+-----------------------------------------------------------------------------------+
| INCOMING REQUEST AT RECEIVER                                                      |
+-----------------------------------------------------------------------------------+
| 1. SERVICE WORKLOAD IDENTITY (Principal)                                          |
|    - Proven via HMAC signature or validated pre-shared key                        |
|    - Bound to X-Caller-Service: hyrrapp-gateway                                   |
|    - Established in SecurityContextHolder: InternalServiceAuthenticationToken     |
|    - Authorities: ROLE_INTERNAL_SERVICE, ROLE_SERVICE_HYRRAPP_GATEWAY             |
|                                                                                   |
| 2. DELEGATED END-USER IDENTITY (Context)                                          |
|    - Carried only on requests forwarded by an authenticated gateway/orchestrator  |
|    - Injected via X-Authenticated-User, X-User-Id, X-User-Roles                   |
|    - Available via ThreadLocal: DelegatedUserContext                              |
|    - Strictly isolated: User roles are NOT merged into the service principal     |
+-----------------------------------------------------------------------------------+
```

### Why They Must Never Be Equated
1. **User JWT Does Not Prove Caller Workload:** An arbitrary external client possessing a valid user JWT cannot be allowed to call internal `/internal/**` microservice endpoints. Only an authenticated workload (the API Gateway) holding the cryptographic secret key may call internal endpoints.
2. **Service Identity Does Not Substitute for User Authorization:** An authenticated calling service cannot bypass tenant isolation or ownership checks on behalf of a user. The downstream receiver verifies resource ownership against `DelegatedUserContext.get().getUserId()` and `InternalTenantContext.getTenantId()`.
3. **No Role Confusion:** If user roles (e.g. `ROLE_ADMIN`, `ROLE_RECRUITER`) were added to the service's `Authentication.getAuthorities()`, a service could accidentally perform operations reserved for users, or vice versa.

---

## 2. Ingress Sanitization & Injection (Gateway Contract)

1. **Ingress Sanitization (Module 10):**
   - The Gateway's [`GatewayHeaderSanitizationFilter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayHeaderSanitizationFilter.java) strips any client-supplied `X-User-Id`, `X-User-Roles`, `X-Authenticated-User`, `X-Caller-Service`, and `X-Internal-Service-Key` from all incoming external HTTP requests.
2. **Authoritative Context Injection:**
   - When the Gateway authenticates a user's JWT via `JwtTokenValidator`, [`GatewayForwardingService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayForwardingService.java) injects:
     - `X-Authenticated-User`: `principal.getUsername()`
     - `X-User-Id`: `principal.getUserId()`
     - `X-User-Roles`: `principal.getRole()`
     - `X-Tenant-Id`: `principal.getTenantId()`
     - `X-Caller-Service`: `hyrrapp-gateway`
     - Cryptographic HMAC signature via `InternalServiceRequestInterceptor`.

---

## 3. Downstream Receiver Handling

1. Downstream filters ([`InternalServiceSecurityFilter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceSecurityFilter.java)) verify caller identity and create:
   - `InternalServiceAuthenticationToken`: principal is the caller service name (e.g. `hyrrapp-gateway`).
   - `DelegatedUserContext`: holds `userId`, `username`, `tenantId`, and `roles`.
2. Post-execution cleanup:
   - `DelegatedUserContext.clear()`
   - `InternalTenantContext.clear()`
   - `CorrelationContext.clear()`
   Executed reliably in a `finally` block to prevent thread contamination.
