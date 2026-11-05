# Module 09 — Gateway Route Remediation Backlog

## 1. Prioritized Remediation Register

This backlog catalogs all verified defects, potential risks, and operational improvements identified during the Module 09 Gateway Route Inventory and Compatibility Audit.

---

### Priority 1: High Severity

#### REM-09-01: Gateway Edge JWT Authentication Enforcement
* **Affected Component:** [`GatewayDispatcherController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java)
* **Evidence:** The controller matches `GatewayRouteDefinition route`, but forwards all incoming requests directly without checking `route.isAuthRequired()`.
* **Business & Security Impact:** Unauthenticated traffic reaches downstream microservice network boundaries before being rejected by downstream filters, causing unnecessary load and relying entirely on downstream defense.
* **Recommended Action:** Implement edge cryptographic JWT validation and claim extraction in Module 10.
* **Module Owner:** Module 10 — Gateway JWT Validation & Header Sanitization.
* **Acceptance Criteria:** Return HTTP 401 Unauthorized at the gateway if `route.isAuthRequired() == true` and no valid, unexpired Bearer token is supplied.

#### REM-09-02: Gateway Edge Role-Based Access Control (RBAC) Enforcement
* **Affected Component:** [`GatewayDispatcherController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java)
* **Evidence:** Route metadata declares `rolesAllowed` (e.g., `["ADMIN", "SUPER_ADMIN"]` for `/api/admin/**` and `/api/super-admin/**`), but the dispatcher does not verify user roles before forwarding.
* **Business & Security Impact:** Administrative paths rely exclusively on downstream monolith Spring Security rules.
* **Recommended Action:** Implement edge role evaluation filter in Module 14.
* **Module Owner:** Module 14 — Profile Service Event Publishing & Inbox / Gateway RBAC.
* **Acceptance Criteria:** Return HTTP 403 Forbidden at the gateway if the caller's JWT lacks one of the required authorities listed in `route.getRolesAllowed()`.

---

### Priority 2: Medium Severity

#### REM-09-03: Rate Limiting Enforcement by Tier
* **Affected Component:** `GatewayRouteDefinition.java` & `GatewayForwardingService.java`
* **Evidence:** Routes declare `rateLimitTier` (`auth`, `api`, `verif_submit`, `subscription_lifecycle`, `premium_insights`), but no edge rate limiter currently checks or increments token buckets before forwarding.
* **Business & Security Impact:** Endpoint abuse or brute force attempts on sensitive paths must be throttled before consuming internal microservice resources.
* **Recommended Action:** Wire Redis-backed Token Bucket rate limiting based on route `rateLimitTier` in Gateway Security Phase.
* **Module Owner:** Gateway Rate Limiting & Abuse Prevention Module.
* **Acceptance Criteria:** Return HTTP 429 Too Many Requests with `Retry-After` header when rate limits are exceeded.

---

### Priority 3: Low Severity (Resolved in Module 09)

#### REM-09-04: Plural vs. Singular Route Mapping Gap (RESOLVED)
* **Affected Component:** [`GatewayRouteRegistry.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java)
* **Evidence:** Frontend `billing.adapter.js` calls `/api/v1/subscriptions/**` (plural), whereas gateway only mapped `/api/subscription/**` (singular). Frontend `company.adapter.js` calls `/api/companies/**` (plural).
* **Resolution:** Added plural route registrations (`subscriptions-v1`, `subscriptions`, `companies`) and controller mappings in Module 09. Verified by 14 automated tests.
* **Status:** CLOSED (Module 09).

#### REM-09-05: Missing Analytics & Webhook Route Mappings (RESOLVED)
* **Affected Component:** [`GatewayRouteRegistry.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java)
* **Evidence:** Frontend `analytics.adapter.js` calls `/api/v1/analytics/**` and `integrations.adapter.js` calls `/api/v1/webhooks/**`, which lacked registered gateway routes.
* **Resolution:** Added route patterns and dispatcher mappings for analytics and webhooks pointing to `core`. Verified by automated tests.
* **Status:** CLOSED (Module 09).
