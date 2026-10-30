# Module 32: API Trust Boundaries & Route Inventory

## 1. Classification of API Trust Tiers
HirrApp divides its attack surface into 6 distinct trust categories:

1. **Public Unauthenticated Tier:** Accessible by anonymous external clients (login, registration, password reset, public job listings, health liveness).
2. **Authenticated Candidate Tier:** Accessible by authenticated users with `ROLE_USER` or `ROLE_CANDIDATE` (profile, applications, offer acceptance, pre-hire checklist, communication inbox).
3. **Privileged Recruiter & Hiring Team Tier:** Accessible only by authorized organizational roles (`RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `COMPANY_ADMIN`, `COMPANY_OWNER`).
4. **Platform Administration Tier:** Accessible only by `ADMIN` and `SUPER_ADMIN` (platform maintenance, system-wide verifications, super-admin metrics).
5. **Internal Service-to-Service Tier (`/internal/**`):** Strictly restricted to internal microservices presenting signed Service JWTs, valid HMAC signatures, or internal pre-shared keys.
6. **Operational Actuator Tier (`/actuator/**`):** Basic health check is public; deep metrics, heap dumps, environment properties, and thread dumps require `ADMIN` or `SUPER_ADMIN`.

---

## 2. Comprehensive Route Inventory across Recruitment Modules

| Route Pattern | HTTP Method | Owning Module | Authentication | Required Authorities | Tenant Boundary | Rate Limit Tier |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `/api/auth/login` | POST | Module 01 (Auth) | None (Public) | None | N/A | `auth` |
| `/api/auth/register` | POST | Module 01 (Auth) | None (Public) | None | N/A | `auth` |
| `/api/v1/jobs` | GET | Module 13 (Jobs) | Optional / Public | None | Public | `job_read` |
| `/api/candidate/offers` | GET | Module 26 (Offers) | Bearer JWT | `ROLE_USER`, `ROLE_CANDIDATE` | Candidate ID | `job_apply` |
| `/api/candidate/offers/{id}/accept` | POST | Module 26 (Offers) | Bearer JWT | `ROLE_USER`, `ROLE_CANDIDATE` | Candidate ID | `job_apply` |
| `/api/candidate/pre-hire` | GET | Module 27 (Pre-Hire) | Bearer JWT | `ROLE_USER`, `ROLE_CANDIDATE` | Candidate ID | `api` |
| `/api/candidate/communications` | GET | Module 28 (Comm) | Bearer JWT | `ROLE_USER`, `ROLE_CANDIDATE` | Candidate ID | `api` |
| `/api/recruitment/screening/**` | ANY | Module 17 (Screening) | Bearer JWT | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Company Tenant | `api` |
| `/api/recruitment/workflow/**` | ANY | Module 18 (Workflow) | Bearer JWT | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Company Tenant | `api` |
| `/api/recruitment/documents/**` | ANY | Module 19 (Docs) | Bearer JWT | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Company Tenant | `verif_upload` |
| `/api/recruitment/decisions/**` | ANY | Module 24 (Decision) | Bearer JWT | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` | Company Tenant | `api` |
| `/api/recruitment/offers/**` | ANY | Module 25 & 26 (Offers) | Bearer JWT | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Company Tenant | `job_mutation` |
| `/api/recruitment/pre-hire/**` | ANY | Module 27 (Pre-Hire) | Bearer JWT | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Company Tenant | `api` |
| `/api/recruitment/communications/**`| ANY | Module 28 (Comm) | Bearer JWT | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Company Tenant | `api` |
| `/api/v1/recruiter/consistency/**` | ANY | Module 31 (Consistency) | Bearer JWT | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Company Tenant | `admin_reconciliation` |
| `/api/v1/recruiter/consumer-inbox/**`| ANY | Module 30 (Inbox) | Bearer JWT | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Company Tenant | `api` |
| `/internal/**` | ANY | Cross-Module Internal | Service Credential | `ROLE_INTERNAL_SERVICE` | Internal Service | `api` |
| `/actuator/health` | GET | Operational | None (Public) | None | N/A | `api` |
| `/actuator/**` | ANY | Operational | Bearer JWT | `ADMIN`, `SUPER_ADMIN` | Platform | `api` |

