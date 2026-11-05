# Gateway Authentication & Authorization Metadata Audit

## 1. Executive Summary & Audit Objective

**HirrApp Microservices Migration — Module 09 Security Audit**
**Target Component:** [`GatewayDispatcherController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java) & [`GatewayRouteRegistry.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java)
**Primary Question:** Does `GatewayDispatcherController` enforce route security metadata (`authRequired` and `rolesAllowed`) before forwarding requests to downstream services? What is the actual runtime security posture?

---

## 2. Evidence-Based Audit Findings

### 2.1 Metadata Declaration vs. Runtime Enforcement
1. **Metadata Declaration Exists:**
   - [`GatewayRouteDefinition`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteDefinition.java) declares:
     ```java
     private boolean authRequired = true;
     private List<String> rolesAllowed = new ArrayList<>();
     ```
   - In [`GatewayRouteRegistry.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java), each route is registered with explicit metadata:
     - `/api/auth/**`: `authRequired = false`
     - `/api/users/**`: `authRequired = true`, `roles = []`
     - `/api/admin/**`: `authRequired = true`, `roles = ["ADMIN", "SUPER_ADMIN"]`
     - `/api/super-admin/**`: `authRequired = true`, `roles = ["ADMIN", "SUPER_ADMIN"]`

2. **Dispatcher Forwarding Behavior (The Confirmed Gap):**
   - In `GatewayDispatcherController.dispatch(...)`:
     ```java
     // 2. Resolve route from registry
     Optional<GatewayRouteDefinition> routeOpt = routeRegistry.matchRoute(uri);
     ...
     GatewayRouteDefinition route = routeOpt.get();

     // 3. Prevent self-forwarding loopback
     ...

     // 4. Construct path preserving query string
     ...

     // 5. Forward request to target downstream microservice
     return forwardingService.forward(route, method, subPath, headers, body, request.getRemoteAddr());
     ```
   - **CONFIRMED FINDING:** The dispatcher matches the route but **does not validate JWT authentication (`route.isAuthRequired()`) nor check roles (`route.getRolesAllowed()`) at the gateway layer** prior to forwarding.

### 2.2 Current Compensating Controls (Monolith & Downstream Security)
- Does this mean protected endpoints are completely unprotected today?
  - **No.** The incoming `Authorization: Bearer <token>` header is passed intact to the downstream target service.
  - The monolith (port 8081) contains full Spring Security enforcement ([`SecurityConfig.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/SecurityConfig.java)):
    - Requests without valid JWTs receive HTTP 401 Unauthorized from the monolith filter chain.
    - Requests without `ADMIN` or `SUPER_ADMIN` roles receive HTTP 403 Forbidden.
  - Similarly, the extracted `hyrrapp-billing-service` (port 8083) enforces tenant context and token claims via its internal security filters.

### 2.3 Microservices Security Risk Analysis
While the monolith currently provides compensating controls, relying solely on downstream services introduces critical microservices architectural risks:
1. **Network Waste:** Unauthenticated or unauthorized requests traverse the edge gateway, consuming bandwidth and internal service connection pools before being rejected downstream.
2. **Edge Validation Gap:** As independent microservices are extracted, every microservice would have to duplicate identical token parsing, key verification, and revocation checking unless validated authoritatively at the gateway edge.
3. **Defense-in-Depth Absence:** If an internal service endpoint misconfigures Spring Security or trusts upstream caller headers blindly, unauthorized access could occur.

---

## 3. Scope Boundary & Recommended Remediation Roadmap

Module 09 is strictly a **route inventory and compatibility module**. Disabling or altering security at this phase would violate the Strangler Fig migration principles.

### Formal Security Hand-Off:
1. **Module 10 — Gateway JWT Validation & Header Sanitization:**
   - Implement gateway-edge cryptographic JWT validation (`NimbusJwtDecoder` / JJWT).
   - Authoritatively reject requests where `route.isAuthRequired() == true` and no valid, unexpired Bearer token is provided with HTTP 401 Unauthorized before forwarding.
   - Extract claims (`sub`, `roles`, `tenantId`) and inject verified internal context headers (`X-Authenticated-User`, `X-User-Roles`).
2. **Module 14 — Gateway Role-Based Access Control (RBAC):**
   - Enforce `route.getRolesAllowed()` at the gateway edge, returning HTTP 403 Forbidden if the authenticated user lacks the required authorities.
