# Module 09 — Gateway Route Inventory & Compatibility

## 1. Executive Summary & Objective

**HirrApp Microservices Migration — Module 09 of 50**
**Phase C:** Edge Routing & Compatibility
**Primary Objective:** Establish an authoritative, evidence-backed canonical inventory of all API gateway routes, their target service mappings, HTTP methods, request formats, frontend consumers, and authentication/authorization metadata. Validate edge route compatibility, backward compatibility with existing monolith endpoints, and isolate internal boundaries.

---

## 2. Actual Gateway Architecture Implementation

Through direct inspection of the repository (`services/hyrrapp-gateway`), the API Gateway is implemented as a high-performance **Spring MVC Reverse-Proxy Dispatcher with Programmatic Dynamic Routing**:
1. **Entry Point & Dispatcher:**
   - [`GatewayDispatcherController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java) intercepts all mapped public routes (`/api/**`, `/internal/**`).
   - Blocks direct public access to internal endpoints (`/internal/**`) with HTTP 403 `FORBIDDEN_INTERNAL_ROUTE`.
   - Prevents self-forwarding loopbacks (`target == 'local' || target == 'gateway'`) with HTTP 502 `GATEWAY_LOOP_PREVENTED`.
2. **Dynamic Route Registry:**
   - [`GatewayRouteRegistry`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java) maintains route definitions in memory (`ConcurrentHashMap`), matched via Spring's `AntPathMatcher`.
   - Supports configuration overrides from externalized `GatewayProperties` (`hyrrapp.gateway.routes.*`).
3. **Forwarding Engine & Resilience:**
   - [`GatewayForwardingService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayForwardingService.java) handles downstream HTTP calls via `RestClient`.
   - Injects correlation tracking (`X-Correlation-ID`) and downstream caller identity (`X-Caller-Service: hyrrapp-gateway`).
   - Integrated with [`CircuitBreakerRegistry`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/CircuitBreakerRegistry.java) and [`RetryPolicy`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/RetryPolicy.java).
4. **Header Sanitization Filter:**
   - [`GatewayHeaderSanitizationFilter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayHeaderSanitizationFilter.java) strips spoofed inbound headers (`X-Internal-Service-Key`, `X-Tenant-ID`, `X-Caller-Service`) on all external requests.

---

## 3. Canonical Gateway Route Inventory Table

The following canonical route registry is verified by automated tests in [`GatewayRouteInventoryAndCompatibilityTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/test/java/com/hyrrapp/gateway/GatewayRouteInventoryAndCompatibilityTest.java):

| Route ID | Path Pattern | Target Service | HTTP Methods | Auth Required | Roles Allowed | Rate Limit Tier | Frontend Consumer Adapter | Target Destination |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `auth` | `/api/auth/**` | `core` | POST, GET, DELETE | No (`false`) | None | `auth` | `auth.adapter.js` | Monolith port 8081 |
| `users` | `/api/users/**` | `core` | GET, PUT, POST, DELETE | Yes (`true`) | None | `api` | `jobs.adapter.js` | Monolith port 8081 |
| `profile` | `/api/profile/**` | `core` | GET, PUT, POST | No (`false`) | None | `api` | Monolith UI | Monolith port 8081 |
| `profile-v1` | `/api/v1/profile/**` | `core` | GET, PUT | No (`false`) | None | `api` | Monolith UI | Monolith port 8081 |
| `company` | `/api/company/**` | `core` | GET, POST, PUT, DELETE | Yes (`true`) | None | `api` | `jobs.adapter.js` | Monolith port 8081 |
| `companies` | `/api/companies/**` | `core` | GET, POST, PUT | Yes (`true`) | None | `api` | `company.adapter.js` | Monolith port 8081 |
| `company-verification` | `/api/company-verification/**` | `core` | GET, POST, PUT | Yes (`true`) | None | `verif_submit` | Monolith UI | Monolith port 8081 |
| `verification-v1` | `/api/v1/verification/**` | `core` | GET, POST | Yes (`true`) | None | `verif_submit` | Monolith UI | Monolith port 8081 |
| `jobs` | `/api/jobs/**` | `core` | GET, POST, PUT, DELETE | Yes (`true`) | None | `api` | `jobs.adapter.js` | Monolith port 8081 |
| `jobs-v1` | `/api/v1/jobs/**` | `core` | GET, POST, PUT | Yes (`true`) | None | `api` | `jobs.adapter.js` | Monolith port 8081 |
| `applications` | `/api/applications/**` | `core` | GET, POST, PUT | Yes (`true`) | None | `api` | `applications.adapter.js` | Monolith port 8081 |
| `applications-v1` | `/api/v1/applications/**` | `core` | GET, POST, PUT | Yes (`true`) | None | `api` | `applications.adapter.js` | Monolith port 8081 |
| `interviews` | `/api/interviews/**` | `core` | GET, POST, PUT | Yes (`true`) | None | `api` | `interviews.adapter.js` | Monolith port 8081 |
| `recommendations-v1` | `/api/v1/recommendations/**` | `core` | GET, POST, DELETE | Yes (`true`) | None | `premium_insights`| `jobs.adapter.js` | Monolith port 8081 |
| `billing` | `/api/billing/**` | `billing` | GET, POST | Yes (`true`) | None | `api` | `billing.adapter.js` | `hyrrapp-billing-service` (8083) |
| `billing-v1` | `/api/v1/billing/**` | `billing` | GET, POST | Yes (`true`) | None | `api` | `billing.adapter.js` | `hyrrapp-billing-service` (8083) |
| `subscription` | `/api/subscription/**` | `billing` | GET, POST, PUT | Yes (`true`) | None | `subscription_lifecycle` | `billing.adapter.js` | `hyrrapp-billing-service` (8083) |
| `subscriptions` | `/api/subscriptions/**` | `billing` | GET, POST, PUT | Yes (`true`) | None | `subscription_lifecycle` | `billing.adapter.js` | `hyrrapp-billing-service` (8083) |
| `subscriptions-v1` | `/api/v1/subscriptions/**` | `billing` | GET, POST, PUT | Yes (`true`) | None | `subscription_lifecycle` | `billing.adapter.js` | `hyrrapp-billing-service` (8083) |
| `notifications` | `/api/notifications/**` | `notification` | GET, POST, PUT, DELETE | Yes (`true`) | None | `api` | Monolith UI | `hyrrapp-notification-service` (8082) |
| `notifications-v1` | `/api/v1/notifications/**` | `notification` | GET, POST, PUT, DELETE | Yes (`true`) | None | `api` | Monolith UI | `hyrrapp-notification-service` (8082) |
| `analytics` | `/api/analytics/**` | `core` | GET | Yes (`true`) | None | `api` | `analytics.adapter.js` | Monolith port 8081 |
| `analytics-v1` | `/api/v1/analytics/**` | `core` | GET | Yes (`true`) | None | `api` | `analytics.adapter.js` | Monolith port 8081 |
| `superadmin` | `/api/super-admin/**` | `core` | GET, POST, PUT, DELETE | Yes (`true`) | `ADMIN`, `SUPER_ADMIN` | `api` | `admin.adapter.js` | Monolith port 8081 |
| `superadmin-v1` | `/api/v1/superadmin/**` | `core` | GET, POST | Yes (`true`) | `ADMIN`, `SUPER_ADMIN` | `api` | `admin.adapter.js` | Monolith port 8081 |
| `admin` | `/api/admin/**` | `core` | GET, POST, PUT, DELETE | Yes (`true`) | `ADMIN`, `SUPER_ADMIN` | `api` | `admin.adapter.js` | Monolith port 8081 |
| `webhooks` | `/api/webhooks/**` | `core` | GET, POST, PUT, DELETE | Yes (`true`) | None | `api` | `integrations.adapter.js`| Monolith port 8081 |
| `webhooks-v1` | `/api/v1/webhooks/**` | `core` | GET, POST, PUT, DELETE | Yes (`true`) | None | `api` | `integrations.adapter.js`| Monolith port 8081 |
| `integrations-v1` | `/api/v1/integrations/**` | `core` | GET | Yes (`true`) | None | `api` | `integrations.adapter.js`| Monolith port 8081 |
| `search-v1` | `/api/v1/search/**` | `core` | GET | No (`false`) | None | `api` | Monolith UI | Monolith port 8081 |
| `actuator-health` | `/actuator/health/**` | `local` | GET | No (`false`) | None | `api` | Prometheus / SRE | Local Gateway Process |
| `internal` | `/internal/**` | `local` | ALL | Yes (`true`) | `INTERNAL_SERVICE` | `api` | None (BLOCKED) | Blocked from External Callers |

---

## 4. Route Discovery Methodology & Evidence

1. **Source Inspection:**
   - Gateway Dispatcher Controller (`GatewayDispatcherController.java`).
   - Default Route Registry (`GatewayRouteRegistry.java`).
   - Spring MVC backend controllers across `com.hyrrapp.modules.*` (Jobs, Users, Company, Billing, Notifications, Follow, etc.).
   - Frontend API integration adapters (`src/main/resources/static/js/api/adapters/*`).
2. **Automated Verification:**
   - 14 automated tests in `services/hyrrapp-gateway/src/test/java/com/hyrrapp/gateway/` validating pattern matching, target extraction, Dynamic Job Form routing, and loopback prevention.
3. **Discrepancy Remediation:**
   - Corrected missing plural routes (`/api/subscriptions/**`, `/api/v1/subscriptions/**`, `/api/companies/**`) and added unmapped domain paths (`/api/v1/analytics/**`, `/api/v1/superadmin/**`, `/api/v1/webhooks/**`).
