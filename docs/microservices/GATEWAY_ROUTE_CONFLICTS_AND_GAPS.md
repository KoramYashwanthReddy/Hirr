# Gateway Route Conflicts, Overlaps, and Gaps Analysis

## 1. Executive Summary

This document presents the findings of an exhaustive audit comparing:
1. Gateway Dispatcher annotations (`@RequestMapping`) in `GatewayDispatcherController.java`.
2. Programmatic Route Registry mappings in `GatewayRouteRegistry.java`.
3. Backend controller request mappings across all monolith modules.
4. Frontend API client adapters in `src/main/resources/static/js/api/adapters/`.

---

## 2. Identified Discrepancies & Resolutions (Module 09)

### 2.1 Plural vs. Singular Route Discrepancies (RESOLVED)
- **Defect 1: Subscription Routes:**
  - *Previous State:* Gateway route registry only included `/api/subscription/**`.
  - *Caller Reality:* Frontend `billing.adapter.js` authoritatively calls `/api/v1/subscriptions/current`, `/api/v1/subscriptions/plans`, `/api/v1/subscriptions/usage`, `/api/v1/subscriptions/history`.
  - *Impact:* Without resolution, browser requests to the canonical subscription endpoints resulted in HTTP 404 `GATEWAY_ROUTE_NOT_FOUND`.
  - *Module 09 Correction:* Registered both `/api/subscriptions/**` and `/api/v1/subscriptions/**` pointing to target `billing` in `GatewayRouteRegistry.java` and added the mappings to `GatewayDispatcherController.java`.
- **Defect 2: Company Routes:**
  - *Previous State:* Gateway route registry only included `/api/company/**`.
  - *Caller Reality:* Frontend `company.adapter.js` calls `/api/companies/{companyId}`, `/api/companies/{companyId}/departments`, etc. Monolith `CompanyViewController` exposes `/api/companies/public/**`.
  - *Impact:* Direct calls through gateway failed.
  - *Module 09 Correction:* Registered `/api/companies/**` pointing to `core`.

### 2.2 Unregistered Canonical v1 Paths (RESOLVED)
- **Defect 3: Analytics Routes:**
  - *Previous State:* `/api/v1/analytics/**` was missing from both dispatcher controller and route registry.
  - *Caller Reality:* Frontend `analytics.adapter.js` calls `/api/v1/analytics/company/dashboard` and `/api/v1/analytics/company/reports/export`.
  - *Module 09 Correction:* Added `/api/analytics/**` and `/api/v1/analytics/**` pointing to `core`.
- **Defect 4: Superadmin Audit Routes:**
  - *Previous State:* Only `/api/super-admin/**` (with hyphen) and `/api/admin/**` were mapped.
  - *Caller Reality:* Frontend `admin.adapter.js` calls `/api/v1/superadmin/audit` (without hyphen).
  - *Module 09 Correction:* Added `/api/v1/superadmin/**` pointing to `core` with roles `ADMIN`, `SUPER_ADMIN`.
- **Defect 5: Webhook & Integration Routes:**
  - *Previous State:* `/api/v1/webhooks/**` was unmapped in the gateway.
  - *Caller Reality:* Frontend `integrations.adapter.js` calls `/api/v1/webhooks/endpoints` and `/api/v1/webhooks/deliveries`.
  - *Module 09 Correction:* Added `/api/webhooks/**` and `/api/v1/webhooks/**` pointing to `core`.

---

## 3. Route Shadowing & Overlap Evaluation

| Pattern A | Pattern B | Evaluation & Order Behavior | Shadowing Risk |
| :--- | :--- | :--- | :--- |
| `/api/jobs/**` | `/api/v1/jobs/**` | Separate non-overlapping prefixes (`/api/jobs/` vs `/api/v1/jobs/`). | None |
| `/api/jobs/**` | `/api/jobs/{id}/application-form` | Both route to target `core`. Dynamic Job Form Candidate endpoints are cleanly forwarded to monolith `DynamicJobFormController`. | None |
| `/api/company/**` | `/api/company/{id}/forms/**` | Both route to target `core`. Dynamic Job Form Recruiter authoring is cleanly forwarded to monolith `DynamicJobFormController`. | None |
| `/api/billing/**` | `/api/v1/billing/**` | Both route to `hyrrapp-billing-service`. | None |
| `/api/subscription/**` | `/api/v1/subscriptions/**` | Both route to `hyrrapp-billing-service`. | None |
| `/internal/**` | All other routes | Explicitly intercepted by `GatewayHeaderSanitizationFilter` and `GatewayDispatcherController`; rejected with HTTP 403. | None (Strict Isolation) |

---

## 4. Remaining Route Gaps for Future Modules

1. **Member Profile Domain Split (Modules 10–15):**
   - Currently, user profiles (`/api/users/**`, `/api/profile/**`, `/api/v1/profile/**`) reside in the monolith `core`.
   - Once `hyrrapp-profile-service` is extracted in Modules 10–15, these routes must be dynamically shifted from `core` to `profile`.
2. **Company Service Cutover (Modules 16–20):**
   - Currently, `/api/company/**` and `/api/companies/**` point to `core`.
   - Will cut over to `hyrrapp-company-service` in Module 20.
3. **Job Service Cutover (Modules 21–24):**
   - `/api/jobs/**` and `/api/v1/jobs/**` will cut over to `hyrrapp-job-service` in Module 24.
