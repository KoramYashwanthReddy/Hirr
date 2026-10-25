# Module 09 — Gateway Route Inventory & Compatibility Test Report

## 1. Test Strategy & Architecture

The testing strategy for Module 09 validates:
1. **Route Registry Integrity:** Global uniqueness of route IDs, non-blank path patterns, and valid target names.
2. **Path Matching & Forwarding Targets:** AntPathMatcher resolution of standard and canonical v1 routes across all business domains.
3. **Plural vs. Singular Compatibility:** Backward compatibility for `/api/subscription/**` alongside `/api/v1/subscriptions/**`, and `/api/company/**` alongside `/api/companies/**`.
4. **Dynamic Job Form Engine Compatibility:** Route resolution for Candidate schemas (`/api/jobs/{id}/application-form`), Candidate validation (`/api/jobs/{id}/application-form/validate`), and Recruiter authoring (`/api/company/{id}/forms/**`).
5. **Security Metadata Audit:** Invariant testing on `authRequired` and `rolesAllowed` properties.
6. **Perimeter Isolation:** Strict blocking of direct external calls to `/internal/**` (HTTP 403 `FORBIDDEN_INTERNAL_ROUTE`) and loopback prevention (HTTP 502 `GATEWAY_LOOP_PREVENTED`).
7. **Protected Database Isolation:** Host PostgreSQL on port 5432 was NOT connected to or modified during any test execution.

---

## 2. Test Execution Commands & Results

### 2.1 Microservices Gateway Test Suite
* **Command:** `.\mvnw.cmd -f services/hyrrapp-gateway/pom.xml test`
* **Working Directory:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
* **Exit Code:** `0` (SUCCESS)
* **Execution Time:** 14.462s
* **Test Classes Executed:**
  - `GatewayRouteInventoryAndCompatibilityTest`: 8 tests run, 0 failures, 0 errors, 0 skipped.
  - `GatewayServiceIntegrationTest`: 6 tests run, 0 failures, 0 errors, 0 skipped.
* **Total Gateway Tests:** 14 run, 14 passed (100% success rate).

### 2.2 Microservices Full Reactor Test Suite
* **Command:** `.\mvnw.cmd -f services/pom.xml test`
* **Working Directory:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
* **Exit Code:** `0` (SUCCESS)
* **Execution Time:** 43.776s
* **Reactor Modules Summary:**
  1. `HirrApp Microservices Aggregator`: SUCCESS
  2. `HirrApp Common Library`: SUCCESS
  3. `HirrApp API Gateway Service`: SUCCESS (14 tests passed)
  4. `HirrApp Notification and Delivery Service`: SUCCESS
  5. `HirrApp Billing and Subscriptions Service`: SUCCESS (7 tests passed)
* **Total Reactor Tests:** All passed with 0 failures, 0 errors.

---

## 3. Detailed Test Catalog: `GatewayRouteInventoryAndCompatibilityTest`

| Test Method | Description | Result |
| :--- | :--- | :--- |
| `testRouteRegistryIntegrity` | Asserts all route IDs are unique, paths start with `/`, targets and positive timeouts exist | PASS |
| `testExtractedServicesRouteResolution` | Asserts `/api/v1/billing/**`, `/api/subscription/**`, `/api/v1/subscriptions/**` resolve to `billing`, and `/api/notifications/**` to `notification` | PASS |
| `testCoreDomainsRouteResolution` | Asserts auth, users, profile, company (singular/plural), applications, interviews, analytics, and webhooks resolve to `core` | PASS |
| `testDynamicJobFormEngineRouting` | Asserts candidate form endpoints resolve to `jobs` and recruiter authoring endpoints resolve to `company` (both targeting `core`) | PASS |
| `testRouteAuthMetadata` | Audits declared `authRequired` and `rolesAllowed` properties across public, authenticated, and admin routes | PASS |
| `testDirectInternalAccessBlockedByDispatcher` | Asserts direct external calls to `/internal/**` are blocked with HTTP 403 `FORBIDDEN_INTERNAL_ROUTE` | PASS |
| `testLocalLoopbackPrevention` | Asserts local/gateway target routes return HTTP 502 `GATEWAY_LOOP_PREVENTED` | PASS |
| `testUnmatchedRouteReturns404` | Asserts unregistered paths on dispatcher return HTTP 404 `GATEWAY_ROUTE_NOT_FOUND` | PASS |

---

## 4. Protected Resource Compliance

* **Host PostgreSQL (Port 5432):** Untouched. All gateway tests executed in isolated mock web application contexts (`MockMvc`) without establishing database network connections.
