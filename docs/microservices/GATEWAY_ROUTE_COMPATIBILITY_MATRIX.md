# Gateway Route Compatibility Matrix

## 1. Scope & Purpose

This matrix establishes the compatibility status between:
1. Public Gateway Route declarations.
2. Downstream backend target implementations (Monolith `core` vs. Extracted Microservices).
3. Discoverable frontend consumer adapters.
4. Authentication and Authorization expectations.

---

## 2. Comprehensive Compatibility Matrix

| Route Path Pattern | HTTP Methods | Current Destination | Target Domain | Contract Compatibility | Auth Status | Frontend Adapter Dependency | Compatibility Result | Action / Remediation |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `/api/auth/login` | POST | Monolith (`core`) | Identity | Compatible | Public | `auth.adapter.js` | PASS | Retain until Auth Service extraction |
| `/api/auth/register` | POST | Monolith (`core`) | Identity | Compatible | Public | `auth.adapter.js` | PASS | Retain until Auth Service extraction |
| `/api/auth/me` | GET | Monolith (`core`) | Identity | Compatible | Authenticated | `auth.adapter.js` | PASS | Retain |
| `/api/auth/sessions/**`| GET, DELETE | Monolith (`core`) | Identity | Compatible | Authenticated | `auth.adapter.js` | PASS | Retain |
| `/api/jobs/**` | GET, POST, PUT | Monolith (`core`) | Jobs | Compatible | Authenticated | `jobs.adapter.js` | PASS | Target for Job Service extraction |
| `/api/v1/jobs/**` | GET, POST, PUT | Monolith (`core`) | Jobs | Compatible | Authenticated | `jobs.adapter.js` | PASS | Canonical Job Catalog route |
| `/api/jobs/{id}/application-form` | GET | Monolith (`core`) | Jobs / Dynamic Form | Compatible | Authenticated | `jobs.adapter.js` | PASS | Candidate form schema retrieval |
| `/api/jobs/{id}/application-form/validate` | POST | Monolith (`core`) | Jobs / Dynamic Form | Compatible | Authenticated | `jobs.adapter.js` | PASS | Candidate answer schema validation |
| `/api/company/{id}/forms/**` | GET, POST, PUT | Monolith (`core`) | Jobs / Dynamic Form | Compatible | Authenticated | `jobs.adapter.js` | PASS | Recruiter form authoring & publish |
| `/api/applications/**` | GET, POST, PUT | Monolith (`core`) | Applications | Compatible | Authenticated | `applications.adapter.js` | PASS | Target for Application Service extraction |
| `/api/v1/applications/**` | GET, POST, PUT | Monolith (`core`) | Applications | Compatible | Authenticated | `applications.adapter.js` | PASS | Canonical Applications route |
| `/api/jobs/{id}/apply` | POST (multipart)| Monolith (`core`) | Applications | Compatible | Authenticated | `applications.adapter.js` | PASS | Resume upload & application submission |
| `/api/companies/**` | GET, PUT | Monolith (`core`) | Company | Compatible | Authenticated | `company.adapter.js` | PASS (Fixed in M09) | Plural mapping added to Registry |
| `/api/company/**` | GET, POST, PUT | Monolith (`core`) | Company | Compatible | Authenticated | Monolith UI | PASS | Singular mapping preserved |
| `/api/interviews/**` | GET, POST, PUT | Monolith (`core`) | Interviews | Compatible | Authenticated | `interviews.adapter.js` | PASS | Target for Interview Service extraction |
| `/api/v1/recommendations/**` | GET, POST, DELETE | Monolith (`core`) | Recommendations | Compatible | Authenticated | `jobs.adapter.js` | PASS | Job match recommendations & saves |
| `/api/billing/**` | GET, POST | `hyrrapp-billing-service` | Billing | Compatible | Authenticated | `billing.adapter.js` | PASS | Reverse-proxy to port 8083 |
| `/api/v1/billing/**` | GET, POST | `hyrrapp-billing-service` | Billing | Compatible | Authenticated | `billing.adapter.js` | PASS | Canonical billing route |
| `/api/subscription/**` | GET, POST, PUT | `hyrrapp-billing-service` | Billing | Compatible | Authenticated | `billing.adapter.js` | PASS | Singular subscription route |
| `/api/subscriptions/**` | GET, POST, PUT | `hyrrapp-billing-service` | Billing | Compatible | Authenticated | `billing.adapter.js` | PASS (Fixed in M09) | Plural subscription route added |
| `/api/v1/subscriptions/**`| GET, POST, PUT | `hyrrapp-billing-service` | Billing | Compatible | Authenticated | `billing.adapter.js` | PASS (Fixed in M09) | Canonical frontend lifecycle route |
| `/api/notifications/**` | GET, POST, PUT, DELETE | `hyrrapp-notification-service` | Notifications | Compatible | Authenticated | Monolith UI | PASS | Reverse-proxy to port 8082 |
| `/api/v1/notifications/**`| GET, POST, PUT, DELETE | `hyrrapp-notification-service` | Notifications | Compatible | Authenticated | Monolith UI | PASS | Canonical notification route |
| `/api/v1/analytics/**` | GET | Monolith (`core`) | Analytics | Compatible | Authenticated | `analytics.adapter.js` | PASS (Fixed in M09) | Analytics route added to Gateway |
| `/api/super-admin/**` | GET, POST, PUT, DELETE | Monolith (`core`) | Governance | Compatible | `ADMIN`, `SUPER_ADMIN` | `admin.adapter.js` | PASS | Admin governance endpoints |
| `/api/v1/superadmin/**`| GET, POST | Monolith (`core`) | Governance | Compatible | `ADMIN`, `SUPER_ADMIN` | `admin.adapter.js` | PASS (Fixed in M09) | Added canonical audit route |
| `/api/v1/webhooks/**` | GET, POST, PUT, DELETE | Monolith (`core`) | Integrations | Compatible | Authenticated | `integrations.adapter.js`| PASS (Fixed in M09) | Webhook delivery & replay route |
| `/api/v1/search/**` | GET | Monolith (`core`) | Search | Compatible | Public | Search UI | PASS | Public search indexing endpoint |
| `/internal/**` | ALL | Local Gateway | Internal / Private | N/A | `INTERNAL_SERVICE` | None | BLOCKED (403) | Protected internal boundary |

---

## 3. Summary of Key Remediations

1. **Subscription Route Alignment:**
   - Previous state: Gateway only registered `/api/subscription/**` (singular).
   - Defect: Frontend `billing.adapter.js` calls `/api/v1/subscriptions/current`, `/api/v1/subscriptions/plans`, etc. (plural). Calls would fail with HTTP 404 `GATEWAY_ROUTE_NOT_FOUND`.
   - Resolution: Added `/api/subscriptions/**` and `/api/v1/subscriptions/**` to `GatewayRouteRegistry` and `GatewayDispatcherController` pointing to `billing`.
2. **Company Route Pluralization:**
   - Previous state: Gateway only registered `/api/company/**` (singular).
   - Defect: Frontend `company.adapter.js` and monolith `FollowController` use `/api/companies/**`.
   - Resolution: Added `/api/companies/**` to `GatewayRouteRegistry` and `GatewayDispatcherController`.
3. **Analytics, Superadmin, and Webhook Routes:**
   - Registered `/api/v1/analytics/**`, `/api/v1/superadmin/**`, and `/api/v1/webhooks/**` to ensure full coverage of frontend adapters.
