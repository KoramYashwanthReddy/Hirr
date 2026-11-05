# Module 06: Identity Propagation & Context Segregation Architecture

## 1. Executive Summary

In a secure distributed microservices architecture, cross-service invocations frequently occur on behalf of an authenticated human user (e.g., when an API Gateway proxies a job search, or a job service requests billing entitlement checks). A severe anti-pattern is conflating **service identity** (the calling workload) with **user identity** (the end-user), or blindly trusting identity headers supplied by incoming HTTP requests.

Module 06 establishes an authoritative, tamper-proof identity propagation architecture across the HirrApp platform:
1. Untrusted client headers (`X-User-Id`, `X-User-Roles`, `X-Tenant-Id`, etc.) are stripped at the perimeter.
2. Verified identity claims from cryptographically authenticated JWTs are injected as downstream headers by trusted intermediaries.
3. Downstream services maintain strict segregation: the authenticated Spring Security principal represents the caller workload (`InternalServiceAuthenticationToken`), while the optional end-user subject context is encapsulated separately in [`DelegatedUserContext`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/DelegatedUserContext.java).
4. Tenant scope is validated against actual database membership and isolated via [`TenantContextHolder`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantContextHolder.java).

---

## 2. Canonical Identity Model

### 2.1 Principal Distinctions

```
┌────────────────────────────────────────────────────────────────────────┐
│                        HTTP Request to Service                         │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │
           ┌────────────────────────┴────────────────────────┐
           ▼                                                 ▼
┌──────────────────────────────────────┐  ┌──────────────────────────────────────┐
│       Service Identity Principal     │  │       Delegated User Subject         │
│  (InternalServiceAuthenticationToken)│  │        (DelegatedUserContext)        │
├──────────────────────────────────────┤  ├──────────────────────────────────────┤
│ Principal: "hyrrapp-gateway"         │  │ UserId: 99                           │
│ Authority: ROLE_INTERNAL_SERVICE     │  │ Username: "sarah@enterprise.org"     │
│ Authority: ROLE_SERVICE_HYRRAPP_...  │  │ TenantId: "505"                      │
│ Authenticated: true                  │  │ Roles: ["RECRUITER", "COMPANY_ADMIN"]│
└──────────────────────────────────────┘  └──────────────────────────────────────┘
```

### 2.2 Core Segregation Invariants
- **Service Identity**: Represents *who is executing the HTTP call*. Proved via HMAC-SHA256 signature or signed Service JWT. Stored in `SecurityContextHolder.getContext().getAuthentication()`.
- **Delegated User Context**: Represents *who requested the action*. Validated by Gateway or upstream service; stored in `ThreadLocal<DelegatedUserContext>`.
- **Tenant Context**: Represents *which company boundary governs data access*. Stored in `ThreadLocal<TenantContextDescriptor>` and `ThreadLocal<InternalTenantContext>`.
- **Zero Privilege Conflation**: An authenticated service calling on behalf of a recruiter user does **not** grant the service user privileges, nor does it elevate the user to internal service privileges (`ROLE_INTERNAL_SERVICE`).

---

## 3. Trusted vs. Untrusted Header Boundary

Public internet clients can trivially forge HTTP request headers. To prevent privilege escalation, spoofing, and tenant hopping, HirrApp enforces strict header sanitization:

| Header Name | Client-Supplied Trust Level | Perimeter Action (`GatewayHeaderSanitizationFilter`) | Downstream Acceptance Rule |
| :--- | :---: | :--- | :--- |
| **`Authorization`** | Untrusted | Validated cryptographically at Gateway edge | Ignored on internal service calls unless Service JWT |
| **`X-Internal-Service-Key`** | Untrusted | **STRIPPED** unconditionally | Accepted only from verified internal network callers |
| **`X-User-Id`** | Untrusted | **STRIPPED** & replaced with verified claim `sub`/`userId` | Accepted only if caller passes service authentication |
| **`X-Authenticated-User`** | Untrusted | **STRIPPED** & replaced with verified email claim | Accepted only if caller passes service authentication |
| **`X-User-Roles`** | Untrusted | **STRIPPED** & replaced with authoritative roles | Accepted only if caller passes service authentication |
| **`X-Tenant-ID` / `X-Company-ID`** | Untrusted | **STRIPPED** & replaced with validated membership ID | Subject to database tenant verification |
| **`X-Correlation-ID`** | Semi-trusted | Sanitized to valid UUID or generated fresh | Propagated across all services |

---

## 4. Context Propagation Pipeline ([`InternalServiceRequestInterceptor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalServiceRequestInterceptor.java))

When an upstream service (or Gateway) initiates an outbound HTTP call to another internal microservice via `RestClient`:

1. **Service Authentication Injection**:
   Calculates HMAC-SHA256 signature with current timestamp and unique nonce, populating:
   - `X-Internal-Signature`
   - `X-Internal-Timestamp`
   - `X-Internal-Nonce`
   - `X-Caller-Service: <local-service-name>`
2. **Tenant Context Propagation**:
   Queries `InternalTenantContext.getTenantId()` or `TenantContextHolder.getTenantId()`. If active, attaches `X-Tenant-ID`.
3. **Delegated User Propagation**:
   Queries `DelegatedUserContext.get()` or Spring Security `UserPrincipal`. If active, populates:
   - `X-User-Id: <user-id>`
   - `X-Authenticated-User: <username-or-email>`
   - `X-User-Roles: <comma-separated-roles>`
4. **Distributed Tracing & Correlation**:
   Extracts `CorrelationContext.getCorrelationId()` and W3C traceparent, attaching `X-Correlation-ID` and `traceparent`.

---

## 5. Downstream Processing & Context Lifecycle

In [`InternalServiceSecurityFilter.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalServiceSecurityFilter.java):

```java
// 1. Authenticate caller workload
boolean authenticated = verifyHmacOrServiceJwt(request);

// 2. Validate caller allowlist
if (!properties.isCallerAllowed(callerService)) {
    sendForbiddenResponse(response, "Unauthorized or unrecognized internal service caller");
    return;
}

// 3. Extract Delegated End-User Identity
String userIdHeader = request.getHeader(DelegatedUserContext.HEADER_USER_ID);
String userNameHeader = request.getHeader(DelegatedUserContext.HEADER_AUTHENTICATED_USER);
String userRolesHeader = request.getHeader(DelegatedUserContext.HEADER_USER_ROLES);
DelegatedUserContext delegatedUser = DelegatedUserContext.fromHeaders(userIdHeader, userNameHeader, userRolesHeader, tenantId);
if (delegatedUser != null) {
    DelegatedUserContext.set(delegatedUser);
}

// 4. Set Authentication Token with Caller Authorities
InternalServiceAuthenticationToken authToken = new InternalServiceAuthenticationToken(callerService, tenantId, delegatedUser);
SecurityContextHolder.getContext().setAuthentication(authToken);

try {
    filterChain.doFilter(request, response);
} finally {
    DelegatedUserContext.clear();
    InternalTenantContext.clear();
    CorrelationContext.clear();
}
```

### Guaranteed Cleanup Invariants
To prevent ThreadLocal memory leaks and cross-request contamination in pooled thread runtimes (such as Tomcat or virtual threads), `DelegatedUserContext.clear()`, `InternalTenantContext.clear()`, and `TenantContextHolder.clear()` are guaranteed to execute in `finally` blocks across all servlet filters.

