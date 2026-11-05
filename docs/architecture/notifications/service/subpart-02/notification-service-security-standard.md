# HirrApp Microservices Security & Identity Integration Standard

## 1. Zero Trust Architecture & Stateless Security

HirrApp microservices operate on a **Zero Trust** architecture. Services do not inherently trust internal network requests or unauthenticated perimeter connections.

### Non-Negotiable Security Tenets:
1. **Stateless Session Management**:
   All services configure `SessionCreationPolicy.STATELESS`. No server-side HTTP sessions or JSESSIONID cookies are maintained.
2. **CSRF Protection Disabled for API Services**:
   Because APIs are strictly stateless and authenticated via `Authorization: Bearer <JWT>`, CSRF is safely disabled (`csrf(AbstractHttpConfigurer::disable)`).
3. **Explicit Endpoint Authorization**:
   Endpoints must be explicitly guarded. Permissive wildcards like `.anyRequest().permitAll()` are strictly prohibited.
4. **Standardized 401 & 403 Envelopes**:
   Authentication failures (401) and Authorization denials (403) return structured JSON responses via custom `AuthenticationEntryPoint` and `AccessDeniedHandler`, preventing default HTML white-label error leakage.

---

## 2. Authentication Filter Chain Pipeline

Incoming requests traverse two primary authentication filters before reaching controller handlers:

```mermaid
flowchart TD
    Req[Incoming HTTP Request] --> SecFilter[SecurityFilterChain]
    SecFilter --> InterceptCheck{Path Matched}
    
    InterceptCheck -- /actuator/**\n/swagger-ui/** --> Permit[Permit All]
    
    InterceptCheck -- Protected /api/** --> JwtFilter[TemplateJwtAuthenticationFilter]
    JwtFilter --> ValidateToken{Valid Bearer JWT?}
    
    ValidateToken -- Yes --> ExtractClaims[Extract userId, role, tenantId]
    ExtractClaims --> BindContext[Set SecurityContext & InternalTenantContext]
    BindContext --> Authorize{RBAC Role Allowed?}
    
    ValidateToken -- No --> EntryPoint[AuthenticationEntryPoint -> 401 JSON]
    Authorize -- Yes --> Controller[Execute Controller Handler]
    Authorize -- No --> DeniedHandler[AccessDeniedHandler -> 403 JSON]
```

---

## 3. Tenant Context & Multi-Tenant Isolation

Multi-tenancy is enforced through `InternalTenantContext`:
- The JWT filter extracts `tenantId` (or `companyId`) from the signed token payload.
- It sets `InternalTenantContext.setTenantId(tenantId)` for the lifespan of the thread.
- A `try-finally` block ensures that `InternalTenantContext.clear()` is called unconditionally at the conclusion of every request, preventing cross-tenant thread-pool contamination.
- In data access layers, tenant ID is automatically applied to SQL `WHERE` clauses.

---

## 4. Inter-Service Authentication (HMAC Request Signing)

For direct machine-to-machine calls between microservices (e.g. Gateway to Notification, Billing to Notification):
- Requests include headers:
  - `X-Internal-Service-Key`: Shared secret token or HMAC-SHA256 signature.
  - `X-Caller-Service`: Identifying caller (e.g. `hyrrapp-gateway`).
  - `X-Tenant-ID`: Propagated tenant context.
- Dedicated `InternalNotificationAuthFilter` verifies the secret and establishes an `INTERNAL_SERVICE` authority principal.

