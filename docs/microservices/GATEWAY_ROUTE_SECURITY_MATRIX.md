# Gateway Route Security Matrix

This matrix documents the perimeter security, authorization, rate-limiting, timeout, and resource-limit governance across all 38 canonical routes managed by the HirrApp API Gateway.

| Route ID | Path Pattern | Permitted Methods | Target Service | Exposure | Auth Required | Roles Allowed | Rate Tier | Timeout Profile | Limit Profile | Identity Propagation | Compatibility Evidence |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `auth` | `/api/auth/**` | POST, GET | `core` | Public | **false** | None | `auth` | `FAST_API` | `AUTH` (64 KB) | None (public edge) | Login, Register, Refresh |
| `users` | `/api/users/**` | GET, PUT, POST | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-User-Roles` | User profiles, account settings |
| `profile` | `/api/profile/**` | GET, PUT, POST | `core` | Hybrid Public/Auth | **false** | None | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | Optional validated principal | Public and private profile endpoints |
| `profile-v1` | `/api/v1/profile/**` | GET, PUT, POST | `core` | Hybrid Public/Auth | **false** | None | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | Optional validated principal | Canonical v1 profile endpoints |
| `resumes` | `/api/resumes/**` | POST, GET, DELETE | `core` | Authenticated | **true** | None | `upload` | `UPLOAD` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id` | Resume parsing, candidate CVs |
| `documents` | `/api/documents/**` | POST, GET, DELETE | `core` | Authenticated | **true** | None | `upload` | `UPLOAD` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id` | Verification docs, portfolio files |
| `files` | `/api/files/**` | POST, GET | `core` | Authenticated | **true** | None | `upload` | `UPLOAD` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id` | General file attachments |
| `company` | `/api/company/**` | GET, PUT, POST | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Company workspace, branding |
| `company-v1` | `/api/v1/company/**` | GET, PUT, POST | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Canonical v1 company routes |
| `company-verification`| `/api/company-verification/**` | POST, GET | `core` | Authenticated | **true** | None | `verif_submit` | `UPLOAD` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Corporate KYC/KYB document submission |
| `verification-v1` | `/api/v1/verification/**` | POST, GET | `core` | Authenticated | **true** | None | `verif_submit` | `UPLOAD` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Canonical v1 verification workflows |
| `jobs` | `/api/jobs/**` | GET, POST, PUT, DELETE | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `FORM` (5 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Job posting, status lifecycle |
| `jobs-v1` | `/api/v1/jobs/**` | GET, POST, PUT, DELETE | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `FORM` (5 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Canonical v1 job lifecycle |
| `applications` | `/api/applications/**` | POST, GET, PUT | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `FORM` (5 MB) | `X-User-Id`, `X-Tenant-Id` | Dynamic Form submission & ledger |
| `applications-v1` | `/api/v1/applications/**` | POST, GET, PUT | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `FORM` (5 MB) | `X-User-Id`, `X-Tenant-Id` | Canonical v1 Dynamic Job Form Engine |
| `interviews` | `/api/interviews/**` | GET, POST, PUT | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id` | Interview scheduling & slots |
| `interviews-v1` | `/api/v1/interviews/**` | GET, POST, PUT | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id` | Canonical v1 interview workflows |
| `recommendations-v1` | `/api/v1/recommendations/**` | GET, POST | `core` | Authenticated | **true** | None | `premium_insights`| `COMPLEX_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id` | AI match scoring, talent pools |
| `billing` | `/api/billing/**` | GET, POST | `billing` | Authenticated | **true** | None | `api` | `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Extracted billing microservice |
| `billing-v1` | `/api/v1/billing/**` | GET, POST | `billing` | Authenticated | **true** | None | `api` | `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Canonical v1 billing plans |
| `subscription` | `/api/subscription/**` | GET, POST | `billing` | Authenticated | **true** | None | `subscription_lifecycle`| `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Subscription checkout & status |
| `subscriptions` | `/api/subscriptions/**` | GET, POST | `billing` | Authenticated | **true** | None | `subscription_lifecycle`| `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Subscription plans, upgrades |
| `subscriptions-v1`| `/api/v1/subscriptions/**`| GET, POST | `billing` | Authenticated | **true** | None | `subscription_lifecycle`| `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Canonical v1 subscription lifecycle |
| `notifications` | `/api/notifications/**`| GET, POST | `notification` | Authenticated | **true** | None | `api` | `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id` | Extracted notification microservice |
| `notifications-v1`| `/api/v1/notifications/**`| GET, POST | `notification` | Authenticated | **true** | None | `api` | `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id` | Canonical v1 notification feeds |
| `companies` | `/api/companies/**` | GET, POST | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Company directories & tenants |
| `companies-v1` | `/api/v1/companies/**` | GET, POST | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | `X-User-Id`, `X-Tenant-Id`, `X-Company-Id` | Canonical v1 company directory |
| `analytics` | `/api/analytics/**` | GET | `core` | Authenticated | **true** | None | `api` | `COMPLEX_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id` | Candidate views, analytics |
| `analytics-v1` | `/api/v1/analytics/**` | GET | `core` | Authenticated | **true** | None | `api` | `COMPLEX_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id` | Canonical v1 analytics metrics |
| `superadmin` | `/api/super-admin/**` | ALL | `core` | Admin Restricted | **true** | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | `X-User-Id`, `X-User-Roles` | Platform governance, audits |
| `superadmin-v1` | `/api/v1/superadmin/**`| ALL | `core` | Admin Restricted | **true** | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | `X-User-Id`, `X-User-Roles` | Canonical v1 superadmin tools |
| `admin` | `/api/admin/**` | ALL | `core` | Admin Restricted | **true** | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `UPLOAD` (10 MB) | `X-User-Id`, `X-User-Roles` | Administrative settings & flags |
| `webhooks` | `/api/webhooks/**` | POST | `core` | Authenticated | **true** | None | `api` | `WEBHOOK` | `STANDARD` (1 MB) | Signature verification header | Inbound provider webhooks |
| `webhooks-v1` | `/api/v1/webhooks/**` | POST | `core` | Authenticated | **true** | None | `api` | `WEBHOOK` | `STANDARD` (1 MB) | Signature verification header | Canonical v1 inbound webhooks |
| `integrations-v1` | `/api/v1/integrations/**`| GET, POST | `core` | Authenticated | **true** | None | `api` | `STANDARD_API` | `STANDARD` (1 MB) | `X-User-Id`, `X-Tenant-Id` | External ATS & CRM connectors |
| `search-v1` | `/api/v1/search/**` | GET | `core` | Public | **false** | None | `api` | `COMPLEX_API` | `STANDARD` (1 MB) | None / Optional principal | Full-text job & talent search |
| `actuator-health` | `/actuator/health/**` | GET | `local` | Operational | **false** | None | `api` | `FAST_API` | `AUTH` (64 KB) | None | Kubernetes / Consul health probes |
| `internal` | `/internal/**` | ALL | `local` | Blocked Externally | **true** | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` (1 MB) | Blocked (HTTP 403) | Protected internal service paths |
