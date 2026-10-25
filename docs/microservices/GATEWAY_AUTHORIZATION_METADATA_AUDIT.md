# Gateway Authorization Metadata Audit

## 1. Executive Summary & Audit Conclusion

**Audit Target:** Route-Level Authorization & Security Metadata Enforcement in [`GatewayDispatcherController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java).
**Prior State (Module 09):** Route definitions contained `authRequired` and `rolesAllowed`, but the dispatcher failed to evaluate them before forwarding requests downstream (Finding REM-09-01 and REM-09-02).
**Current State (Module 10 Verified):** **FULLY ENFORCED.** `GatewayDispatcherController` explicitly parses Bearer tokens via `GatewayJwtValidator`, validates signatures and expiration, enforces `authRequired`, and matches user roles against `rolesAllowed`.

---

## 2. Route Security Policy Audit Table

The following table reflects the audited and active security enforcement applied at the gateway edge:

| Route ID | Path Pattern | `authRequired` | `rolesAllowed` | Edge Enforcement Action | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `auth` | `/api/auth/**` | `false` | None | Public: Allowed without token | PASS |
| `profile` | `/api/profile/**` | `false` | None | Public: Allowed without token | PASS |
| `profile-v1` | `/api/v1/profile/**` | `false` | None | Public: Allowed without token | PASS |
| `search-v1` | `/api/v1/search/**` | `false` | None | Public: Allowed without token | PASS |
| `actuator-health`| `/actuator/health/**` | `false` | None | Public: Allowed without token | PASS |
| `users` | `/api/users/**` | `true` | None | Authenticated: Valid token required | PASS |
| `company` | `/api/company/**` | `true` | None | Authenticated: Valid token required | PASS |
| `companies` | `/api/companies/**` | `true` | None | Authenticated: Valid token required | PASS |
| `company-verification`| `/api/company-verification/**`| `true` | None | Authenticated: Valid token required | PASS |
| `verification-v1` | `/api/v1/verification/**` | `true` | None | Authenticated: Valid token required | PASS |
| `jobs` | `/api/jobs/**` | `true` | None | Authenticated: Valid token required | PASS |
| `jobs-v1` | `/api/v1/jobs/**` | `true` | None | Authenticated: Valid token required | PASS |
| `applications` | `/api/applications/**` | `true` | None | Authenticated: Valid token required | PASS |
| `applications-v1`| `/api/v1/applications/**` | `true` | None | Authenticated: Valid token required | PASS |
| `interviews` | `/api/interviews/**` | `true` | None | Authenticated: Valid token required | PASS |
| `recommendations-v1`| `/api/v1/recommendations/**` | `true` | None | Authenticated: Valid token required | PASS |
| `billing` | `/api/billing/**` | `true` | None | Authenticated: Valid token required | PASS |
| `billing-v1` | `/api/v1/billing/**` | `true` | None | Authenticated: Valid token required | PASS |
| `subscription` | `/api/subscription/**` | `true` | None | Authenticated: Valid token required | PASS |
| `subscriptions` | `/api/subscriptions/**` | `true` | None | Authenticated: Valid token required | PASS |
| `subscriptions-v1`| `/api/v1/subscriptions/**` | `true` | None | Authenticated: Valid token required | PASS |
| `notifications` | `/api/notifications/**` | `true` | None | Authenticated: Valid token required | PASS |
| `notifications-v1`| `/api/v1/notifications/**` | `true` | None | Authenticated: Valid token required | PASS |
| `analytics` | `/api/analytics/**` | `true` | None | Authenticated: Valid token required | PASS |
| `analytics-v1` | `/api/v1/analytics/**` | `true` | None | Authenticated: Valid token required | PASS |
| `superadmin` | `/api/super-admin/**` | `true` | `ADMIN`, `SUPER_ADMIN` | Role Governed: Must have `ADMIN` or `SUPER_ADMIN` | PASS |
| `superadmin-v1` | `/api/v1/superadmin/**` | `true` | `ADMIN`, `SUPER_ADMIN` | Role Governed: Must have `ADMIN` or `SUPER_ADMIN` | PASS |
| `admin` | `/api/admin/**` | `true` | `ADMIN`, `SUPER_ADMIN` | Role Governed: Must have `ADMIN` or `SUPER_ADMIN` | PASS |
| `webhooks` | `/api/webhooks/**` | `true` | None | Authenticated: Valid token required | PASS |
| `webhooks-v1` | `/api/v1/webhooks/**` | `true` | None | Authenticated: Valid token required | PASS |
| `integrations-v1`| `/api/v1/integrations/**` | `true` | None | Authenticated: Valid token required | PASS |
| `internal` | `/internal/**` | `true` | `INTERNAL_SERVICE` | Perimeter Blocked: HTTP 403 Forbidden | PASS |

---

## 3. Verified Edge Enforcement Logic

In [`GatewayDispatcherController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java):
1. **Unauthenticated Access:** Returns HTTP 401 `GATEWAY_UNAUTHORIZED` if `route.isAuthRequired() == true` and token is missing, expired, malformed, or has an invalid signature.
2. **Insufficient Roles:** Returns HTTP 403 `GATEWAY_FORBIDDEN` if `route.getRolesAllowed()` is populated and the user principal does not possess at least one of the required roles.
3. **Public Access:** If `route.isAuthRequired() == false`, unauthenticated callers are forwarded without error. If a valid token is present, user claims are optionally extracted and forwarded.
4. **Internal Endpoint Protection:** Calls to `/internal/**` are blocked immediately before route matching with HTTP 403 `FORBIDDEN_INTERNAL_ROUTE`.
