# Gateway Route Limits Matrix

**Module:** 13 of 50  
**Phase:** C — API Gateway, Security & Traffic Management  
**Author:** Principal API Gateway Architect  
**Status:** ACTIVE  
**Enforcement Boundary:** `services/hyrrapp-gateway` (`GatewayRouteRegistry`, `GatewayPolicyResolver`)

---

## 1. Route-Level Resource Limits & Timeout Matrix

The following matrix documents the canonical route inventory, destination mapping, timeout budgets, payload size limits, and security boundaries enforced at the HirrApp API Gateway:

| Route ID | Path Pattern | Destination Target | Timeout Profile | Effective Connect / Read Timeout | Body Limit Profile | Max Body Limit | Auth Required | Roles Permitted | Rate Tier | Evidence Source |
|---|---|---|---|---|---|---|---|---|---|---|
| `auth` | `/api/auth/**` | `core` | `FAST_API` | 1,000 ms / 2,000 ms | `AUTH` | 64 KB | **FALSE** | Any | `auth` | `GatewayRouteRegistry.java` |
| `users` | `/api/users/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Any authenticated | `api` | `GatewayRouteRegistry.java` |
| `profile` | `/api/profile/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `UPLOAD` | 10 MB | **FALSE** | Public / Opt Token | `api` | `GatewayRouteRegistry.java` |
| `profile-v1` | `/api/v1/profile/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `UPLOAD` | 10 MB | **FALSE** | Public / Opt Token | `api` | `GatewayRouteRegistry.java` |
| `company` | `/api/company/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `UPLOAD` | 10 MB | **TRUE** | Company Roles | `api` | `GatewayRouteRegistry.java` |
| `company-verification` | `/api/company-verification/**` | `core` | `UPLOAD` | 3,000 ms / 15,000 ms | `UPLOAD` | 10 MB | **TRUE** | Company Admin / Owner | `verif_submit` | `GatewayRouteRegistry.java` |
| `verification-v1` | `/api/v1/verification/**` | `core` | `UPLOAD` | 3,000 ms / 15,000 ms | `UPLOAD` | 10 MB | **TRUE** | Company Admin / Owner | `verif_submit` | `GatewayRouteRegistry.java` |
| `jobs` | `/api/jobs/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `FORM` | 5 MB | **TRUE** | Recruiter / Employer | `api` | `GatewayRouteRegistry.java` |
| `jobs-v1` | `/api/v1/jobs/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `FORM` | 5 MB | **TRUE** | Recruiter / Employer | `api` | `GatewayRouteRegistry.java` |
| `applications` | `/api/applications/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `FORM` | 5 MB | **TRUE** | Candidate / Recruiter | `api` | `GatewayRouteRegistry.java` |
| `applications-v1` | `/api/v1/applications/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `FORM` | 5 MB | **TRUE** | Candidate / Recruiter | `api` | `GatewayRouteRegistry.java` |
| `interviews` | `/api/interviews/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Interviewer / Recruiter | `api` | `GatewayRouteRegistry.java` |
| `recommendations-v1` | `/api/v1/recommendations/**` | `core` | `COMPLEX_API` | 3,000 ms / 8,000 ms | `STANDARD` | 1 MB | **TRUE** | Job Seeker / Recruiter | `premium_insights`| `GatewayRouteRegistry.java` |
| `billing` | `/api/billing/**` | `billing` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Employer / Owner | `api` | `GatewayRouteRegistry.java` |
| `billing-v1` | `/api/v1/billing/**` | `billing` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Employer / Owner | `api` | `GatewayRouteRegistry.java` |
| `subscription` | `/api/subscription/**` | `billing` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Employer / Owner | `subscription_lifecycle` | `GatewayRouteRegistry.java` |
| `subscriptions` | `/api/subscriptions/**` | `billing` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Employer / Owner | `subscription_lifecycle` | `GatewayRouteRegistry.java` |
| `subscriptions-v1` | `/api/v1/subscriptions/**` | `billing` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Employer / Owner | `subscription_lifecycle` | `GatewayRouteRegistry.java` |
| `notifications` | `/api/notifications/**` | `notification` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Any authenticated | `api` | `GatewayRouteRegistry.java` |
| `notifications-v1` | `/api/v1/notifications/**` | `notification` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Any authenticated | `api` | `GatewayRouteRegistry.java` |
| `companies` | `/api/companies/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `UPLOAD` | 10 MB | **TRUE** | Employer / Owner | `api` | `GatewayRouteRegistry.java` |
| `analytics` | `/api/analytics/**` | `core` | `COMPLEX_API` | 3,000 ms / 8,000 ms | `STANDARD` | 1 MB | **TRUE** | Recruiter / Admin | `api` | `GatewayRouteRegistry.java` |
| `analytics-v1` | `/api/v1/analytics/**` | `core` | `COMPLEX_API` | 3,000 ms / 8,000 ms | `STANDARD` | 1 MB | **TRUE** | Recruiter / Admin | `api` | `GatewayRouteRegistry.java` |
| `superadmin` | `/api/super-admin/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `UPLOAD` | 10 MB | **TRUE** | ADMIN, SUPER_ADMIN | `api` | `GatewayRouteRegistry.java` |
| `superadmin-v1` | `/api/v1/superadmin/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `UPLOAD` | 10 MB | **TRUE** | ADMIN, SUPER_ADMIN | `api` | `GatewayRouteRegistry.java` |
| `admin` | `/api/admin/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `UPLOAD` | 10 MB | **TRUE** | ADMIN, SUPER_ADMIN | `api` | `GatewayRouteRegistry.java` |
| `webhooks` | `/api/webhooks/**` | `core` | `WEBHOOK` | 2,000 ms / 5,000 ms | `STANDARD` | 1 MB | **TRUE** | Webhook Signer | `api` | `GatewayRouteRegistry.java` |
| `webhooks-v1` | `/api/v1/webhooks/**` | `core` | `WEBHOOK` | 2,000 ms / 5,000 ms | `STANDARD` | 1 MB | **TRUE** | Webhook Signer | `api` | `GatewayRouteRegistry.java` |
| `integrations-v1` | `/api/v1/integrations/**` | `core` | `STANDARD_API` | 2,000 ms / 4,000 ms | `STANDARD` | 1 MB | **TRUE** | Enterprise ATS Integrator| `api` | `GatewayRouteRegistry.java` |
| `search-v1` | `/api/v1/search/**` | `core` | `COMPLEX_API` | 3,000 ms / 8,000 ms | `STANDARD` | 1 MB | **FALSE** | Public Search | `api` | `GatewayRouteRegistry.java` |
| `actuator-health` | `/actuator/health/**` | `local` | `FAST_API` | 1,000 ms / 2,000 ms | `AUTH` | 64 KB | **FALSE** | Platform Monitor | `api` | `GatewayRouteRegistry.java` |
| `internal` | `/internal/**` | `local` | `FAST_API` | 1,000 ms / 2,000 ms | `STANDARD` | 1 MB | **TRUE** | INTERNAL_SERVICE | `api` | `GatewayRouteRegistry.java` |
